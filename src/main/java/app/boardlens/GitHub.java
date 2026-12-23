package app.boardlens;

import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

class GitHub {
 static final String API="https://api.github.com", LOGIN="https://github.com/login/";
 final String client;
 GitHub(String client){this.client=client;}
 static class Expired extends IOException {
  Expired(){super("GitHub authorization expired or was revoked. Connect again.");}
 }

 HttpURLConnection open(URL url)throws IOException{
  HttpURLConnection c=(HttpURLConnection)url.openConnection();
  c.setInstanceFollowRedirects(false);
  c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setUseCaches(false);
  c.setRequestProperty("User-Agent","BoardLens-Android");
  return c;
 }
 HttpURLConnection request(String url,String token,String body)throws IOException{
  HttpURLConnection c=open(new URL(url));
  c.setRequestProperty("Accept","application/json");
  if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
  if(body!=null){
   c.setDoOutput(true);
   c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
   try(OutputStream out=c.getOutputStream()){out.write(body.getBytes(UTF_8));}
  }
  int status=c.getResponseCode();
  if(status==200 || (status==400 && body!=null) || (status==302 && token!=null))return c;
  c.disconnect();
  if(status==401 && token!=null)throw new Expired();
  if(status==404 && body!=null)throw new IOException("Check the GitHub App client ID and enable Device Flow.");
  if(status==403 || status==404)throw new IOException("Check GitHub App installation, repository access, Contents permission and API limits.");
  throw new IOException("GitHub request failed (HTTP "+status+").");
 }
 JSONObject json(String url,String token,String body)throws Exception{
  HttpURLConnection c=request(url,token,body);
  try(InputStream in=c.getResponseCode()==400?c.getErrorStream():c.getInputStream()){
   if(in==null)throw new IOException("GitHub rejected the sign-in request.");
   ByteArrayOutputStream data=new ByteArrayOutputStream();
   byte[] block=new byte[8192];
   for(int n;(n=in.read(block))!=-1;){
    if(data.size()+n>8*1024*1024)throw new IOException("GitHub response too large.");
    data.write(block,0,n);
   }
   return new JSONObject(data.toString("UTF-8"));
  }finally{c.disconnect();}
 }
 JSONObject oauth(String path,String params)throws Exception{
  JSONObject r=json(LOGIN+path,null,"client_id="+URLEncoder.encode(client,"UTF-8")+params);
  switch(r.optString("error")){
   case "":case "authorization_pending":case "slow_down":return r;
   case "device_flow_disabled":throw new IOException("GitHub sign-in is disabled. The GitHub App owner must enable Device Flow in General settings.");
   case "access_denied":throw new IOException("GitHub authorization declined.");
   case "expired_token":throw new IOException("Code expired. Connect again.");
   case "bad_refresh_token":case "invalid_grant":throw new Expired();
   default:throw new IOException("Check the client ID and enable Device Flow in your GitHub App.");
  }
 }
 JSONObject start()throws Exception{return oauth("device/code","");}
 JSONObject poll(String code)throws Exception{
  return oauth("oauth/access_token","&grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code&device_code="+URLEncoder.encode(code,"UTF-8"));
 }
 static int nextDelay(JSONObject r,int delay){
  return "slow_down".equals(r.optString("error"))?Math.max(delay+5,r.optInt("interval")):delay;
 }
 static JSONObject session(JSONObject response)throws Exception{
  JSONObject s=new JSONObject().put("access_token",response.getString("access_token"));
  if(response.has("expires_in"))s.put("until",System.currentTimeMillis()+1000L*response.getLong("expires_in"));
  if(response.has("refresh_token"))s.put("refresh_token",response.getString("refresh_token"));
  return s;
 }
 JSONObject refresh(JSONObject s)throws Exception{
  if(s.optLong("until",Long.MAX_VALUE)>System.currentTimeMillis()+60000)return s;
  if(!s.has("refresh_token"))throw new Expired();
  return session(oauth("oauth/access_token","&grant_type=refresh_token&refresh_token="+URLEncoder.encode(s.getString("refresh_token"),"UTF-8")));
 }
 interface Entry {void read(JSONObject item)throws Exception;}
 void pages(String path,String key,String token,Entry entry)throws Exception{
  for(int page=1;;page++){
   if(Thread.currentThread().isInterrupted())throw new InterruptedException();
   JSONObject response=json(API+path+"?per_page=100&page="+page,token,null);
   JSONArray items=response.getJSONArray(key);
   for(int i=0;i<items.length();i++)entry.read(items.getJSONObject(i));
   if(items.length()<100 || page*100>=response.optInt("total_count",Integer.MAX_VALUE))return;
  }
 }
 static class Account{
  final String login;
  final Map<String,Boolean> repos=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
  Account(String login){this.login=login;}
 }
 Account list(String token)throws Exception{
  Account account=new Account(json(API+"/user",token,null).getString("login"));
  pages("/user/installations","installations",token,installation->{
   if(!installation.isNull("suspended_at"))return;
   pages("/user/installations/"+installation.getLong("id")+"/repositories","repositories",token,
    repo->account.repos.put(repo.getString("full_name"),repo.getBoolean("private")));
  });
  return account;
 }
 InputStream archive(String repo,String token)throws IOException{
  if(!repo.matches("[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+")||repo.endsWith("/.")||repo.endsWith("/.."))throw new IOException("Invalid repository.");
  HttpURLConnection c=request(API+"/repos/"+repo+"/zipball",token,null);
  String redirect=c.getHeaderField("Location");c.disconnect();
  if(redirect==null)throw new IOException("Missing GitHub download link.");
  URL target=new URL(redirect);
  if(!"https".equals(target.getProtocol())||!"codeload.github.com".equals(target.getAuthority()))
   throw new IOException("Unexpected GitHub download host.");
  // Signed temporary URL. Never forward the bearer token or log the URL.
  try{
   HttpURLConnection download=open(target);
   if(download.getResponseCode()!=200){download.disconnect();throw new IOException();}
   return new FilterInputStream(download.getInputStream()){
    public int read(byte[] b,int off,int len)throws IOException{
     try{return super.read(b,off,len);}catch(IOException e){throw new IOException("GitHub download interrupted.");}
    }
    public void close()throws IOException{try{super.close();}finally{download.disconnect();}}
   };
  }catch(IOException e){throw new IOException("Cannot download archive. Check the default branch and Contents permission.");}
 }
}
