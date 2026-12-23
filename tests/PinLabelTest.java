package app.boardlens;

public class PinLabelTest {
 static String label(String type,String name){
  return PinLabel.caption(new Design.Reader("(pad 31 "+type+" rect (pinfunction \""+name+"\"))").read(0));
 }
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  check(label("smd","VSSA_31").equals("31 VSSA"));
  check(label("smd","ADC_2").equals("31 ADC_2"));
  check(label("smd","31_31").isEmpty());
  check(label("smd","~").isEmpty());
  check(label("thru_hole","VSSA").isEmpty());
  PinLabel pad=new PinLabel("31 VSSA",1.35f,.35f,180);
  check(pad.angle==0);
  check(pad.size(35,3.8f,13)==0);
  check(pad.size(42,3.8f,13)*42>=10);
  check(pad.size(42,9,13)==0);
  check(pad.size(120,9,13)*120==13);
  check(new PinLabel("37 PA3",.35f,1.35f,0).angle==-90);
  check(new PinLabel("37 PA3",.35f,1.35f,90).angle==0);
  System.out.println("Pin captions, zoom, fit and rotation OK");
 }
}
