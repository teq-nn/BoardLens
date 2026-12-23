package app.boardlens;

import android.content.SharedPreferences;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;
import static java.nio.charset.StandardCharsets.UTF_8;

final class GitHubSession {
 static final String ALIAS="boardlens.github";
 final SharedPreferences prefs;
 GitHubSession(SharedPreferences prefs){this.prefs=prefs;}
 boolean connected(){return prefs.contains("session");}
 void clear(){prefs.edit().remove("session").remove("iv").apply();}
 private SecretKey key()throws Exception{
  KeyStore store=KeyStore.getInstance("AndroidKeyStore");
  store.load(null);
  if(store.containsAlias(ALIAS))return (SecretKey)store.getKey(ALIAS,null);
  KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
  gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
  return gen.generateKey();
 }
 void save(JSONObject session)throws Exception{
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
  c.init(Cipher.ENCRYPT_MODE,key());
  byte[] encrypted=c.doFinal(session.toString().getBytes(UTF_8));
  if(!prefs.edit().putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP))
    .putString("session",Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit())
   throw new java.io.IOException("Could not save GitHub login.");
 }
 String token(GitHub api)throws Exception{
  JSONObject saved;
  try{
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
   c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(prefs.getString("iv",""),0)));
   saved=new JSONObject(new String(c.doFinal(Base64.decode(prefs.getString("session",""),0)),UTF_8));
  }catch(Exception e){throw new GitHub.Expired();}
  JSONObject current=api.refresh(saved);
  if(current!=saved)save(current);
  return current.getString("access_token");
 }
}
