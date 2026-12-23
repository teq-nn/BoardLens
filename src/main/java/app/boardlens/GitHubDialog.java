package app.boardlens;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.SystemClock;
import android.text.TextWatcher;
import android.text.Editable;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

final class GitHubDialog {
 static final String CLIENT_ID=BuildConfig.GITHUB_CLIENT_ID;
 static final String INSTALL=BuildConfig.GITHUB_INSTALL_URL;
 final Main m;
 final SharedPreferences prefs;
 final GitHubSession session;
 AlertDialog progress;
 Future<?> job;
 GitHubDialog(Main main){
  m=main;
  prefs=m.getSharedPreferences("github",0);
  session=new GitHubSession(prefs);
  // A login from an earlier build belongs to its original GitHub App.
  if(!CLIENT_ID.isEmpty()&&!CLIENT_ID.equals(prefs.getString("client",""))){
   prefs.edit().remove("session").remove("iv").putString("client",CLIENT_ID).apply();
  }
 }
 String client(){return CLIENT_ID.isEmpty()?prefs.getString("client",""):CLIENT_ID;}
 void show(){
  boolean linked=session.connected();
  List<String> options=new ArrayList<>();
  options.add(linked?"My repositories":"Connect to GitHub");
  options.add("Open public repository");
  if(linked)options.add("Disconnect");
  else if(CLIENT_ID.isEmpty())options.add("GitHub App client ID");
  new AlertDialog.Builder(m).setTitle("GitHub").setItems(options.toArray(new String[0]),(d,i)->{
   if(i==1)publicRepo();
   else if(i==2){if(linked)disconnect();else configure(false);}
   else if(linked)browse();
   else if(client().isEmpty())configure(true);
   else if(!INSTALL.isEmpty())installation(false);
   else connect();
  }).show();
 }
 void installation(boolean linked){
  AlertDialog dialog=new AlertDialog.Builder(m).setTitle(linked?"Repository access":"Connect to GitHub")
   .setMessage("Install BoardLens on GitHub and select the repositories to share for read-only access. Then return here and tap "+
    (linked?"Reload.":"Sign in. If already installed, go straight to Sign in."))
   .setNeutralButton("Install app",null).setNegativeButton("Cancel",null)
   .setPositiveButton(linked?"Reload":"Sign in",(d,i)->{if(linked)browse();else connect();}).show();
  // Keep the dialog open while the user selects repositories in the browser.
  dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
   try{m.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(INSTALL)));}
   catch(ActivityNotFoundException e){m.toast("Open "+INSTALL+" in a browser");}
  });
 }
 void publicRepo(){
  EditText input=new EditText(m);input.setSingleLine();input.setHint("owner/repo or GitHub ZIP URL");
  new AlertDialog.Builder(m).setTitle("Public GitHub repository").setView(input)
   .setPositiveButton("Download",(d,j)->{String url=input.getText().toString().trim();download("P"+url,false);})
   .setNegativeButton("Cancel",null).show();
 }
 void configure(boolean start){
  EditText input=new EditText(m);input.setSingleLine();input.setHint("Iv1.… or Iv23…");input.setText(client());
  AlertDialog dialog=new AlertDialog.Builder(m).setTitle("GitHub App client ID")
   .setMessage("Enter the public client ID of your installed BoardLens GitHub App. Never enter a token or secret.")
   .setView(input).setPositiveButton(start?"Connect":"Save",null).setNegativeButton("Cancel",null).show();
  dialog.getButton(-1).setOnClickListener(v->{
   String id=input.getText().toString().trim();
   if(!id.matches("Iv[A-Za-z0-9._-]{8,60}")){input.setError("Use the client ID from GitHub App settings");return;}
   prefs.edit().putString("client",id).apply();dialog.dismiss();
   if(start)connect();
  });
 }
 void disconnect(){
  new AlertDialog.Builder(m).setTitle("Disconnect GitHub?")
   .setMessage("Removes the login from this device. The last ZIP stays available offline. Revoke authorization separately in GitHub Settings → Applications.")
   .setPositiveButton("Disconnect",(d,i)->{session.clear();m.toast("GitHub disconnected");})
   .setNegativeButton("Cancel",null).show();
 }
 synchronized void close(){
  if(job!=null)job.cancel(true);
  if(progress!=null)progress.dismiss();
  progress=null;
 }
 void submit(String message,Callable<Runnable> task){submit(message,null,task);}
 void submit(String message,String button,Callable<Runnable> task){
  AlertDialog dialog=new AlertDialog.Builder(m).setTitle("GitHub").setMessage(message)
   .setPositiveButton(button,null).setNegativeButton("Cancel",(d,i)->close()).setOnCancelListener(d->close()).show();
  progress=dialog;
  job=m.worker.submit(()->{
   try{
    Runnable next=task.call();
    m.runOnUiThread(()->{
     if(progress!=dialog)return;
     progress=null;dialog.dismiss();next.run();
    });
   }catch(Exception e){
    m.runOnUiThread(()->{
     if(progress!=dialog)return;
     progress=null;dialog.dismiss();
     if(e instanceof GitHub.Expired)session.clear();
     String msg=e.getClass()==java.io.IOException.class||e instanceof GitHub.Expired?
      e.getMessage():"Could not connect or save login. Check your network and try again.";
     new AlertDialog.Builder(m).setTitle("GitHub").setMessage(msg).setPositiveButton("OK",null).show();
    });
   }
  });
 }
 void connect(){
  GitHub api=new GitHub(client());
  submit("Requesting a sign-in code…",()->{
   JSONObject r=api.start();
   String user=r.getString("user_code"),code=r.getString("device_code");
   long end=SystemClock.elapsedRealtime()+r.getLong("expires_in")*1000L;
   int delay=Math.max(5,r.optInt("interval",5));
   return ()->authorize(api,user,code,end,delay);
  });
 }
 void authorize(GitHub api,String user,String code,long end,int initial){
  submit("Your code    "+user+"\n\nEnter this code at github.com/login/device and confirm the BoardLens app.\n\nWaiting for authorization…","Copy code & open GitHub",()->{
   int delay=initial;
   while(true){
    Thread.sleep(delay*1000L);
    if(SystemClock.elapsedRealtime()>=end)throw new java.io.IOException("Code expired. Connect again.");
    JSONObject r=api.poll(code);
    if(r.has("access_token")){
     if(Thread.currentThread().isInterrupted())throw new InterruptedException();
     JSONObject result=GitHub.session(r);
     synchronized(this){
      if(Thread.currentThread().isInterrupted())throw new InterruptedException();
      session.save(result);
     }
     return this::browse;
    }
    delay=GitHub.nextDelay(r,delay);
   }
  });
  AlertDialog dialog=progress;
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   m.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("GitHub code",user));
   try{m.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/login/device")));}
   catch(ActivityNotFoundException e){m.toast("Open github.com/login/device on another device");}
  });
 }
 void browse(){
  GitHub api=new GitHub(client());
  submit("Loading repositories…",()->{
   GitHub.Account account=api.list(session.token(api));
   return ()->repositories(account);
  });
 }
 void repositories(GitHub.Account account){
  if(account.repos.isEmpty()&&!INSTALL.isEmpty()){installation(true);return;}
  LinearLayout layout=m.row(false);
  EditText search=new EditText(m);search.setSingleLine();search.setHint("Search repositories");
  m.add(layout,search,-1,-2,0);
  ListView rows=new ListView(m);m.add(layout,rows,-1,320,1);
  TextView empty=new TextView(m);empty.setPadding(m.dp(16),m.dp(12),m.dp(16),m.dp(12));
  empty.setText(account.repos.isEmpty()?"Install the GitHub App on your account and select repositories, then open My repositories again.":"No matches");
  m.add(layout,empty,-1,-2,0);rows.setEmptyView(empty);
  ArrayAdapter<String> adapter=new ArrayAdapter<>(m,android.R.layout.simple_list_item_1,new ArrayList<>());
  rows.setAdapter(adapter);
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void afterTextChanged(Editable s){}
   public void onTextChanged(CharSequence s,int a,int b,int c){
    String query=s.toString().toLowerCase(Locale.ROOT);
    adapter.setNotifyOnChange(false);adapter.clear();
    for(String name:account.repos.keySet())if(name.toLowerCase(Locale.ROOT).contains(query))
     adapter.add(name+(account.repos.get(name)?"   ·   Private":"   ·   Public"));
    adapter.notifyDataSetChanged();
   }
  });
  search.setText("");
  AlertDialog.Builder builder=new AlertDialog.Builder(m).setTitle("GitHub  ·  @"+account.login).setView(layout)
   .setNegativeButton("Close",null).setNeutralButton("Disconnect",(d,i)->disconnect());
  if(!INSTALL.isEmpty())builder.setPositiveButton("Access",(d,i)->installation(true));
  AlertDialog dialog=builder.show();
  rows.setOnItemClickListener((v,t,i,id)->{
   String repo=adapter.getItem(i).split(" ",2)[0];dialog.dismiss();
   download("A"+repo,false);
  });
 }
 // Store only the input repository or archive reference, never a signed URL.
 void download(String origin,boolean updating){
  String repo=origin.substring(1);
  if(origin.startsWith("P")){
   m.load(()->m.github(repo),true,origin,updating);
   return;
  }
  if(!session.connected()){m.toast("Connect to GitHub first");show();return;}
  GitHub api=new GitHub(client());
  m.load(()->{
   try{return api.archive(repo,session.token(api));}
   catch(GitHub.Expired e){session.clear();throw e;}
  },true,origin,updating);
 }
}
