package app.boardlens;

import org.json.*;
import java.util.*;
import java.net.*;
import java.io.*;

public class GitHubTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static class Stub extends GitHub {
  String redirect="https://codeload.github.com/u/demo/zip/main?temporary=example";
  Stub(){super("Iv1.example");}
  JSONObject json(String url,String token,String body)throws Exception{
   if(url.startsWith(LOGIN)){
    check(token==null && body.startsWith("client_id=Iv1.example&")&&!body.contains("client_secret"));
    if(body.contains("refresh_token=old%2Btest"))return new JSONObject("{access_token:'new',refresh_token:'next',expires_in:3600}");
    if(body.endsWith("=no"))return new JSONObject("{error:'access_denied'}");
    if(body.endsWith("=wait"))return new JSONObject("{error:'slow_down',interval:12}");
    throw new AssertionError(body);
   }
   check("new".equals(token));
   if(url.endsWith("/user"))return new JSONObject("{login:'tester'}");
   if(url.contains("/installations?"))return new JSONObject("{installations:[{id:1,suspended_at:null},{id:2,suspended_at:'today'}]}");
   check(url.contains("/installations/1/repositories?"));
   JSONArray items=new JSONArray();
   int start=url.endsWith("page=1")?0:100;
   for(int i=start;i<Math.min(start+100,101);i++)
    items.put(new JSONObject().put("full_name","u/demo"+i).put("private",i==100));
   return new JSONObject().put("repositories",items).put("total_count",101);
  }
  HttpURLConnection open(URL url){
   return new HttpURLConnection(url){
    public int getResponseCode(){
     if(url.getHost().equals("api.github.com")){
      check("Bearer new".equals(getRequestProperty("Authorization")));
      check(url.getPath().equals("/repos/u/demo/zipball"));return 302;
     }
     check(getRequestProperty("Authorization")==null && url.getHost().equals("codeload.github.com"));
     return 200;
    }
    public String getHeaderField(String key){return redirect;}
    public InputStream getInputStream(){return new ByteArrayInputStream(new byte[]{1});}
    public void connect(){}
    public boolean usingProxy(){return false;}
    public void disconnect(){}
   };
  }
 }
 public static void main(String[] args)throws Exception{
  GitHub disabled=new GitHub("Iv1.example"){
   HttpURLConnection open(URL url){
    return new HttpURLConnection(url){
     public int getResponseCode(){return 400;}
     public OutputStream getOutputStream(){return new ByteArrayOutputStream();}
     public InputStream getErrorStream(){return new ByteArrayInputStream("{error:'device_flow_disabled'}".getBytes());}
     public void connect(){}
     public boolean usingProxy(){return false;}
     public void disconnect(){}
    };
   }
  };
  try{disabled.start();throw new AssertionError();}catch(IOException e){check(e.getMessage().contains("Device Flow"));}
  Stub api=new Stub();
  check(GitHub.nextDelay(api.poll("wait"),5)==12);
  try{api.poll("no");throw new AssertionError();}catch(IOException expected){}
  JSONObject session=api.refresh(new JSONObject("{until:1,refresh_token:'old+test'}"));
  check(api.refresh(session)==session && session.getString("refresh_token").equals("next"));
  GitHub.Account a=api.list(session.getString("access_token"));
  check(a.login.equals("tester")&&a.repos.size()==101&&a.repos.get("u/demo100"));
  check(api.archive("u/demo","new").read()==1);
  api.redirect="https://other.invalid/demo";
  try{api.archive("u/demo","new");throw new AssertionError();}catch(IOException expected){}
  System.out.println("GitHub polling, renewal, pagination and archive redirect checks OK");
 }
}
