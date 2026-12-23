package app.boardlens;

final class PinLabel {
 final String text;
 final float length, thickness, angle;

 PinLabel(String text,float width,float height,float rotation){
  this.text=text;
  length=Math.max(width,height);
  thickness=Math.min(width,height);
  float axis=(rotation+(height>width?-90:0))%180;
  angle=axis>=90?axis-180:axis< -90?axis+180:axis;
 }

 static String caption(Design.N pad){
  String number=pad.s(0),name=pad.g("pinfunction").trim();
  if(!pad.s(1).equals("smd")||number.isEmpty())return "";
  if(name.endsWith("_"+number))name=name.substring(0,name.length()-number.length()-1);
  if(name.isEmpty()||name.equals("~")||name.equals(number))return "";
  return number+" "+name;
 }

 // Screen dimensions in dp keep the detail threshold consistent across devices.
 float size(float dpPerMm,float textWidthEm,float target){
  if(dpPerMm<36)return 0;
  float fit=Math.min(thickness*.78f,length*.88f/textWidthEm);
  return fit*dpPerMm>=10?Math.min(fit,target/dpPerMm):0;
 }
}
