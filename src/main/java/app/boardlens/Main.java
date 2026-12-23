package app.boardlens;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.util.zip.*;
import java.util.concurrent.*;
import static app.boardlens.Design.*;

public class Main extends Activity {
 static final int BG=0xff0d1721,PANEL=0xff172937,MINT=0xff59e3c2,WHITE=0xffeff6fc,MUTED=0xffa4bbcf;
 float density;
 Lens lens;TextView title,details,copy,area,layers,search,labels;
 TextView[] tabs=new TextView[3];
 LinearLayout root;
 String ref="",remote="";
 TextView refresh;
 Deque<SheetIndex.Page> parents=new ArrayDeque<>();
 SheetIndex index;
 String sheetPath;
 int mode;
 Design[] designs=new Design[2];
 Map<String,File> files=new TreeMap<>();
 ExecutorService worker=Executors.newSingleThreadExecutor();
 boolean busy;
 int dp(float x){return Math.round(x*density);}
 LinearLayout row(boolean horizontal){
  LinearLayout l=new LinearLayout(this);l.setOrientation(horizontal?0:1);l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 void add(LinearLayout parent,View v,int width,int height,float weight){
  parent.addView(v,new LinearLayout.LayoutParams(width<0?width:dp(width),height<0?height:dp(height),weight));
 }
 void style(TextView v,int bg,int fg){
  GradientDrawable shape=new GradientDrawable();shape.setColor(bg);shape.setCornerRadius(dp(8));v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff),shape,null));v.setTextColor(fg);
 }
 TextView button(LinearLayout parent,String name,Runnable r){
  TextView v=new TextView(this);v.setText(name);v.setTextSize(14);v.setGravity(Gravity.CENTER);v.setTypeface(Typeface.create("sans-serif-medium",0));v.setFocusable(true);
  style(v,PANEL,WHITE);v.setOnClickListener(t->{if(!busy)r.run();});
  if(Arrays.asList("Fit","Find","Area","Layers","Labels","Files").contains(name)){
   Tools icon=new Tools(name);icon.setBounds(0,0,dp(22),dp(22));v.setCompoundDrawables(null,icon,null,null);
   v.setCompoundDrawablePadding(dp(3));v.setTextSize(12);v.setPadding(0,dp(6),0,dp(4));add(parent,v,0,56,1);
  }else add(parent,v,0,46,1);return v;
 }
 void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
 protected void onCreate(Bundle b){
  super.onCreate(b);density=getResources().getDisplayMetrics().density;
  root=row(false);root.setBackgroundColor(PANEL);
  if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  LinearLayout top=row(true);top.setPadding(dp(12),dp(4),dp(8),dp(4));add(root,top,-1,56,0);
  ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.icon);add(top,icon,38,38,0);
  title=button(top,"BoardLens",this::help);title.setGravity(Gravity.CENTER_VERTICAL);title.setPadding(dp(8),0,0,0);
  title.setSingleLine();title.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);title.setTextSize(18);
  refresh=button(top,"Refresh",()->githubDialog().download(remote,true));
  refresh.setLayoutParams(new LinearLayout.LayoutParams(dp(80),dp(46)));refresh.setVisibility(View.GONE);
  TextView open=button(top,"Open ZIP",this::open);open.setLayoutParams(new LinearLayout.LayoutParams(dp(96),dp(46)));style(open,0xff213b48,MINT);
  LinearLayout bar=row(true);bar.setPadding(dp(8),0,dp(8),dp(4));add(root,bar,-1,50,0);
  for(int i=0;i<3;i++){int j=i;tabs[i]=button(bar,new String[]{"Schematic","PCB","3D"}[i],()->switchTo(j));}
  lens=new Lens(this);add(root,lens,-1,0,1);
  LinearLayout tools=row(true);tools.setPadding(dp(6),0,dp(6),0);add(root,tools,-1,62,0);
  button(tools,"Fit",()->lens.fit());search=button(tools,"Find",this::search);
  area=button(tools,"Area",()->{lens.area=!lens.area;status();});layers=button(tools,"Layers",this::layers);
  labels=button(tools,"Labels",this::labels);
  button(tools,"Files",this::chooseFile);
  LinearLayout footer=row(true);footer.setBackgroundColor(0xff10202c);footer.setPadding(dp(15),0,dp(10),0);add(root,footer,-1,76,0);
  details=button(footer,"Opening…",this::help);details.setGravity(Gravity.CENTER_VERTICAL);details.setTextSize(13);details.setMaxLines(3);details.setEllipsize(android.text.TextUtils.TruncateAt.END);
  style(details,0,MUTED);
  copy=button(footer,"Copy ref",this::copy);copy.setLayoutParams(new LinearLayout.LayoutParams(dp(99),dp(46)));
  setContentView(root);
  File[] old=getCacheDir().listFiles((dir,n)->n.startsWith("lens")&&n.endsWith(".cad"));
  if(old!=null)for(File f:old)f.delete();
  File last=new File(getFilesDir(),"last.zip");
  if(last.exists())load(()->new FileInputStream(last),false,getPreferences(0).getString("remote",""),false);else demo();
 }
 void help(){
  new AlertDialog.Builder(this).setTitle("BoardLens   /   Review").setMessage("Tap a part to select it. Switch between Schematic and PCB to follow its reference across sheets. PCB labels use footprint references even when silkscreen is hidden. Tap blank space or hold anywhere for a point. Choose Area and drag a box. Copy ref sends plain text to your clipboard.\n\nAdaptive labels reveal more detail as you zoom. Choose Labels to increase text size or restore the original scale.\n\nPinch to zoom, double-tap to zoom in, drag to pan. In 3D drag to rotate, use two fingers to pan. 3D uses a rectangular board envelope and estimated component bodies.\n\nFiles lists all sheets and boards. KiCad 6+ preview. Some geometry, fields and hierarchical instances may be missing.").setPositiveButton("Got it",null).show();
 }
 void resetIndex(){
  parents.clear();sheetPath=null;
  String key=designs[1]==null?null:pair(designs[1].file);
  if(key==null||!files.containsKey(key))key=designs[0]==null?null:designs[0].file;
  index=key==null?null:new SheetIndex(files,key);
 }
 void followPart(){
  String selected=ref,link=lens.part.link;
  String current=designs[0]==null?"":designs[0].file;
  runJob(()->{
   SheetIndex.Page page=index.find(selected,link,current);
   if(page==null)return ()->{status();toast("No schematic symbol found for "+selected);};
   Design target=read(files,page.file,page.path);
   return ()->{
    parents.clear();
    for(SheetIndex.Page p=page.parent;p!=null;p=p.parent)parents.addLast(p);
    sheetPath=page.path;designs[0]=target;mode=0;lens.show(target,false,selected);
   };
  });
  details.setText("Finding "+selected+" in schematic…");
 }
 void switchTo(int i){
  if(i==0&&mode!=0&&index!=null&&lens.part!=null&&!ref.isEmpty()&&lens.d==designs[1]){
   followPart();return;
  }
  Design d=designs[Math.min(i,1)];if(d==null){toast(i>0?"No board geometry available in this project.":"Select a schematic in Files.");return;}
  mode=i;lens.show(d,i==2,ref);
  if(!ref.isEmpty()&&lens.part==null)toast(ref+" is not in this file");
 }
 static String fmt(String s,Object... args){return String.format(Locale.US,s,args);}
 static String point(float x,float y){return fmt("(%.3f, %.3f) mm",x,y);}
 void status(){
  Design d=lens.d;if(d==null)return;
  title.setOnClickListener(v->{if(!busy){if(mode==0&&!parents.isEmpty())up();else help();}});
  title.setText((mode==0&&!parents.isEmpty()?"‹  ":"")+new File(d.file).getName().replaceFirst("\\.kicad_.*",""));
  for(int i=0;i<3;i++){
   style(tabs[i],PANEL,designs[Math.min(i,1)]==null?0xff8395a7:mode==i?MINT:MUTED);
   ColorDrawable line=new ColorDrawable(mode==i?MINT:0);line.setBounds(0,0,dp(64),dp(3));
   tabs[i].setCompoundDrawables(null,null,null,line);tabs[i].setSelected(mode==i);
  }
  layers.setVisibility(mode==1?0:8);labels.setVisibility(mode!=2?0:8);area.setVisibility(mode==2?8:0);search.setVisibility(mode==2?8:0);
  style(area,lens.area?0xff514531:PANEL,lens.area?GOLD:WHITE);
  Part p=lens.part;RectF r=lens.selection;
  String s=mode==2?"3D approximation\nDrag to rotate · Pinch to zoom":"Tap a part or hold for a point\nPinch to zoom · Tap here for help";
  if(!d.sheets.isEmpty())s="Tap a sheet to open it\nHold for a point or drag with Area";
  if(p!=null)s=p.ref+"   "+p.value+"\n"+point(p.x,p.y);
  if(r!=null)s=r.isEmpty()?"Point\n"+point(r.left,r.top):fmt("Area   %.2f × %.2f mm\n",r.width(),r.height())+point(r.left,r.top);
  if(lens.area)s="Drag across the design\nTap Area again to cancel";
  details.setTextColor(p==null&&r==null?MUTED:WHITE);
  details.setTypeface((p!=null||r!=null)?Typeface.MONOSPACE:Typeface.DEFAULT);
  details.setText(s);boolean active=!lens.area&&(r!=null||p!=null);
  copy.setEnabled(active);style(copy,active?GOLD:0xff223343,active?BG:MUTED);
 }
 void copy(){
  Design d=lens.d;Part p=lens.part;RectF r=lens.selection;
  StringBuilder b=new StringBuilder("KiCad "+(d.pcb?"PCB":"schematic")+" | "+d.file+"\n");
  if(p!=null){
   b.append(p.ref+" | "+p.value+" | "+p.type+" | at "+point(p.x,p.y)+" | "+p.angle+"° "+p.layer);
   Design other=designs[d.pcb?0:1];Part q=other==null?null:other.find(p.ref);
   if(q!=null)b.append("\nAlso in "+other.file+" at "+point(q.x,q.y)+" "+q.layer);
  }else if(r!=null){
   b.append(r.isEmpty()?"Point ":"Area from ").append(point(r.left,r.top));
   if(!r.isEmpty()){
    b.append(" to "+point(r.right,r.bottom));Set<String> refs=new LinkedHashSet<>();
    for(Part q:d.parts)if(RectF.intersects(r,q.box)&&!q.ref.isEmpty())refs.add(q.ref);
    if(!refs.isEmpty())b.append("\nIntersecting parts: "+String.join(", ",refs));
   }
  }
  b.append("\nAbsolute file coordinates, +X right, +Y down.");
  if(d.pcb){List<String> ls=new ArrayList<>(d.layers);ls.removeAll(d.hidden);b.append("\nEnabled layers: "+String.join(", ",ls));}
  ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("KiCad reference",b.toString()));toast("Reference copied");
 }
 void labels(){
  if(mode==1){
   new AlertDialog.Builder(this).setTitle("PCB references")
    .setSingleChoiceItems(new String[]{"Adaptive","Adaptive · larger text","Original layers only"},lens.pcbMode,(dlg,i)->{
     lens.pcbMode=i;getPreferences(0).edit().putInt("pcbMode",i).apply();
     lens.invalidate();dlg.dismiss();
    }).setNegativeButton("Cancel",null).show();
   return;
  }
  new AlertDialog.Builder(this).setTitle("Schematic labels")
   .setSingleChoiceItems(new String[]{"Adaptive","Adaptive · larger text","Original scale"},lens.labelMode,(dlg,i)->{
    lens.labelMode=i;getPreferences(0).edit().putInt("labelMode",i).apply();
    lens.invalidate();dlg.dismiss();
   }).setNegativeButton("Cancel",null).show();
 }
 void layers(){
  String[] ls=lens.d.layers.toArray(new String[0]);boolean[] checked=new boolean[ls.length];
  for(int i=0;i<ls.length;i++)checked[i]=!lens.d.hidden.contains(ls[i]);
  new AlertDialog.Builder(this).setTitle("PCB layers").setMultiChoiceItems(ls,checked,(dialog,i,on)->{
   if(on)lens.d.hidden.remove(ls[i]);else lens.d.hidden.add(ls[i]);lens.invalidate();
  }).setPositiveButton("Done",null).setNeutralButton("Show all",(dialog,i)->{lens.d.hidden.clear();lens.invalidate();}).show();
 }
 void search(){
  EditText input=new EditText(this);input.setHint("Reference or value");input.setSingleLine();
  LinearLayout list=row(false);add(list,input,-1,56,0);
  ListView rows=new ListView(this);add(list,rows,-1,300,0);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Find part").setView(list).setNegativeButton("Cancel",null).create();
  Map<String,Part> index=new TreeMap<>();
  for(Part p:lens.d.parts)if(!p.ref.isEmpty())index.put(p.ref+"    "+p.value,p);
  ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>(index.keySet()));
  rows.setAdapter(adapter);rows.setOnItemClickListener((v,t,i,id)->{lens.focus(index.get(adapter.getItem(i)));dialog.dismiss();});
  input.addTextChangedListener(new android.text.TextWatcher(){
   public void onTextChanged(CharSequence s,int a,int b,int c){adapter.getFilter().filter(s);}
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void afterTextChanged(android.text.Editable s){}
  });dialog.show();
 }
 GitHubDialog git;
 GitHubDialog githubDialog(){if(git==null)git=new GitHubDialog(this);return git;}
 void open(){
  new AlertDialog.Builder(this).setTitle("Open project").setItems(new String[]{"ZIP from device","GitHub repository","Built-in demo","How to review"},(dialog,i)->{
   if(i==0)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),1);
   if(i==1)githubDialog().show();
   if(i==2)demo();if(i==3)help();
  }).show();
 }
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(result==RESULT_OK&&data!=null&&data.getData()!=null)load(()->getContentResolver().openInputStream(data.getData()),true);
 }
 InputStream github(String s)throws Exception{
  String[] a=s.replaceFirst("^https://github.com/","").split("/",3);
  if(a.length<2||!a[0].matches("[\\w.-]+")||!a[1].matches("[\\w.-]+"))throw new IOException("Enter owner/repo or a github.com archive URL");
  String rev="HEAD";
  if(a.length==3&&!a[2].isEmpty()){
   if(!a[2].matches("archive/[\\w./-]+\\.zip"))throw new IOException("Use the repository root or a GitHub archive ZIP link");
   rev=a[2].substring(8,a[2].length()-4);
  }
  URLConnection con=new URL("https://codeload.github.com/"+a[0]+"/"+a[1].replaceFirst("\\.git$","")+"/zip/"+rev).openConnection();
  con.setUseCaches(false);con.setConnectTimeout(15000);con.setReadTimeout(30000);return con.getInputStream();
 }
 interface Source{InputStream get()throws Exception;}
 void demo(){load(()->getAssets().open("Demo.zip"),false);}
 void transfer(InputStream in,File file,long limit)throws Exception{
  try(OutputStream out=new FileOutputStream(file)){
   byte[] buf=new byte[32768];int n;
   while((n=in.read(buf))!=-1){if((limit-=n)<0)throw new IOException("Project exceeds import limit");out.write(buf,0,n);}
  }
 }
 void runJob(Callable<Runnable> task){
  busy=true;copy.setEnabled(false);style(copy,0xff223343,MUTED);details.setText("Opening project…");
  worker.execute(()->{
   try{Runnable done=task.call();runOnUiThread(()->{busy=false;done.run();});}
   catch(Exception|OutOfMemoryError e){
    android.util.Log.e("BoardLens","Import",e);
    new File(getFilesDir(),"incoming.zip").delete();
    File[] partial=getCacheDir().listFiles((dir,n)->n.startsWith("lens")&&n.endsWith(".cad"));
    if(partial!=null)for(File f:partial)if(!files.containsValue(f))f.delete();
    runOnUiThread(()->{busy=false;details.setText("Open a KiCad ZIP");status();
     new AlertDialog.Builder(this).setTitle("Could not open project").setMessage(e instanceof IOException||e instanceof IllegalArgumentException?e.getMessage():"Invalid or oversized KiCad file").setPositiveButton("OK",null).show();});
   }
  });
 }
 void load(Source source,boolean remember){load(source,remember,"",false);}
 void load(Source source,boolean remember,String origin,boolean updating){
  String selected=updating&&lens.d!=null?lens.d.file:"";
  int previousMode=mode;
  runJob(()->{
   File tmp=new File(getFilesDir(),"incoming.zip");
   try(InputStream in=source.get()){transfer(in,tmp,160L<<20);}
   Map<String,File> next=new TreeMap<>();
   try(ZipFile zip=new ZipFile(tmp)){
    Enumeration<? extends ZipEntry> entries=zip.entries();long remain=96L<<20;
    while(entries.hasMoreElements()){
     ZipEntry entry=entries.nextElement();String name=entry.getName();
     if(!name.matches(".*\\.kicad_(pcb|sch)")||name.contains("__MACOSX")||name.contains("-backups/"))continue;
     if(next.size()>=256)throw new IOException("Too many KiCad files");
     File f=File.createTempFile("lens",".cad",getCacheDir());
     try(InputStream in=zip.getInputStream(entry)){transfer(in,f,Math.min(remain,24L<<20));}
     next.put(name,f);remain-=f.length();
    }
   }finally{if(!remember)tmp.delete();}
   if(next.isEmpty())throw new IOException("No .kicad_sch or .kicad_pcb found");
   String first=next.keySet().iterator().next();
   for(String name:next.keySet())if(name.endsWith("_pcb")&&next.containsKey(pair(name)))first=name;
   if(!next.containsKey(pair(first)))for(String name:next.keySet())if(name.endsWith("_pcb"))first=name;
   // The top-level directory of a GitHub ZIP may contain a new commit hash.
   if(!selected.isEmpty()){
    String suffix=selected.substring(selected.indexOf('/')+1);
    for(String name:next.keySet())if(name.substring(name.indexOf('/')+1).equals(suffix)){first=name;break;}
   }
   Design[] out=parse(next,first);
   if(remember&&!tmp.renameTo(new File(getFilesDir(),"last.zip")))throw new IOException("Cannot save the ZIP. Check available storage.");
   if(remember)getPreferences(0).edit().putString("remote",origin).commit();
   return ()->{
    remote=origin;refresh.setVisibility(remote.isEmpty()?View.GONE:View.VISIBLE);
    refresh.setContentDescription(remote.isEmpty()?"Refresh":"Refresh from GitHub · "+remote.substring(1));
    if(updating)toast("Updated from GitHub");
    for(File f:files.values())f.delete();files=next;designs=out;ref="";resetIndex();switchTo(updating&&out[Math.min(previousMode,1)]!=null?previousMode:(out[1]!=null?1:0));
    if(updating)return;
    if(out[1]==null&&out[0]!=null&&!out[0].sheets.isEmpty())toast("Schematic opened. No board geometry available.");
    else if(next.size()>(out[0]!=null&&out[1]!=null?2:1)&&(out[0]==null||out[0].sheets.isEmpty()||next.keySet().stream().filter(n->n.endsWith("_pcb")).count()>1))chooseFile();
   };
  });
  if(updating)details.setText("Refreshing from GitHub…");
 }
 static String pair(String s){return s.substring(0,s.length()-3)+(s.endsWith("pcb")?"sch":"pcb");}
 Design read(Map<String,File> map,String key)throws Exception{return read(map,key,null);}
 Design read(Map<String,File> map,String key,String path)throws Exception{
  Design result=new Design(key,new String(java.nio.file.Files.readAllBytes(map.get(key).toPath()),"UTF-8"),path);
  android.util.Log.i("BoardLens","Parsed "+result.parts.size()+" parts and "+result.items.size()+" drawing objects");
  return result;
 }
 Design[] parse(Map<String,File> map,String key)throws Exception{
  int i=key.endsWith("pcb")?1:0;Design[] out=new Design[2];out[i]=read(map,key);
  String other=pair(key);
  if(!map.containsKey(other)){
   List<String> candidates=new ArrayList<>();
   for(String n:map.keySet())if(n.endsWith(i==1?"sch":"pcb"))candidates.add(n);
   if(candidates.size()==1&&Objects.equals(new File(key).getParent(),new File(candidates.get(0)).getParent()))other=candidates.get(0);
  }
  if(map.containsKey(other))out[1-i]=read(map,other);
  if(out[1]!=null&&out[1].bounds.isEmpty()){
   out[1]=null;
   if(out[0]==null&&!map.containsKey(other)){
    for(String name:map.keySet())if(name.endsWith("_sch")){out[0]=read(map,name);break;}
   }
   if(out[0]==null)throw new IOException("The PCB has no visible geometry and there is no schematic.");
  }
  return out;
 }
 void sheet(String target,String sheetId){
  String key=SheetIndex.relative(lens.d.file,target);
  if(!files.containsKey(key)){toast("Sheet not found: "+target);return;}
  runJob(()->{
   String parentFile=lens.d.file;
   SheetIndex.Sheet from=index.load(parentFile);
   String base=sheetPath==null?"/"+from.id:sheetPath;
   String childPath=base+"/"+sheetId;
   Design child=read(files,key,childPath);return ()->{
   parents.push(new SheetIndex.Page(parentFile,base,null));sheetPath=childPath;ref="";designs[0]=child;switchTo(0);
  };});
 }
 void up(){
  runJob(()->{SheetIndex.Page p=parents.peek();Design parent=read(files,p.file,p.path);return ()->{
   parents.pop();sheetPath=p.path;ref="";designs[0]=parent;switchTo(0);
  };});
 }
 @Override public void onBackPressed(){
  if(!busy&&mode==0&&!parents.isEmpty())up();else if(!busy)super.onBackPressed();
 }
 void chooseFile(){
  if(files.isEmpty()){open();return;}
  String[] names=files.keySet().toArray(new String[0]);
  new AlertDialog.Builder(this).setTitle("Boards & sheets").setItems(Arrays.stream(names).map(n->n.substring(n.indexOf('/')+1)).toArray(String[]::new),(d,i)->{
   String key=names[i];int idx=key.endsWith("pcb")?1:0;
   runJob(()->{Design[] next=parse(files,key);
    if(next[1-idx]==null&&designs[1-idx]!=null){
     boolean related=Objects.equals(new File(key).getParent(),new File(designs[1-idx].file).getParent());
     if(idx==0&&index!=null&&!related){index.build();related=index.cache.containsKey(key);}
     if(related)next[1-idx]=designs[1-idx];
    }
    return ()->{boolean sameBoard=idx==0&&index!=null&&next[1]==designs[1]&&next[1]!=null;
    parents.clear();sheetPath=null;designs=next;if(!sameBoard)resetIndex();
    if(idx==0&&next[0]!=null&&next[0].find(ref)==null)ref="";
    if(idx==0)mode=0;
    switchTo(next[idx]==null?1-idx:idx);if(next[idx]==null)toast("This PCB has no visible geometry.");
   };});
  }).show();
 }
 protected void onDestroy(){if(git!=null)git.close();worker.shutdownNow();super.onDestroy();}
}
