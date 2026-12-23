package app.boardlens;
import android.graphics.*;
import android.view.*;
import java.util.*;
import static app.boardlens.Design.*;

class Lens extends View {
 final Main host;
 Design d; Part part;
 int labelMode,pcbMode;
 BoardLabels refs;
 Labels labels;
 RectF selection;
 boolean orbit,area,moved,multi;
 float zoom,base,tx,ty,downX,downY,lastX,lastY,yaw=-25,tilt=48;
 Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
 ScaleGestureDetector pinch;
 GestureDetector gesture;
 long start;
 Lens(Main h){
  super(h);host=h;pcbMode=h.getPreferences(0).getInt("pcbMode",0);labelMode=h.getPreferences(0).getInt("labelMode",0);setBackgroundColor(Main.BG);
  pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
  pen.setTextAlign(Paint.Align.CENTER);pen.setTypeface(Typeface.MONOSPACE);
  pinch=new ScaleGestureDetector(h,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   public boolean onScale(ScaleGestureDetector g){scale(g.getFocusX(),g.getFocusY(),g.getScaleFactor());return true;}
  });
  pinch.setQuickScaleEnabled(false);
  gesture=new GestureDetector(h,new GestureDetector.SimpleOnGestureListener(){
   public boolean onDown(MotionEvent e){return true;}
   public boolean onDoubleTap(MotionEvent e){scale(e.getX(),e.getY(),2);multi=true;return true;}
  });
 }
 void scale(float x,float y,float f){
  float z=Math.min(Math.max(300*host.density,base*4),Math.max(base*.35f,zoom*f));
  tx=x+(tx-x)*z/zoom;ty=y+(ty-y)*z/zoom;zoom=z;invalidate();
 }
 void show(Design design,boolean three,String ref){
  d=design;refs=d.pcb&&!three?new BoardLabels(d):null;labels=d.pcb?null:new Labels(d);orbit=three;area=false;selection=null;part=d.find(ref);yaw=-25;tilt=48;
  fit();if(part!=null&&!orbit)focus(part);
  host.status();invalidate();
 }
 void fit(){
  if(d==null||getWidth()==0||getHeight()==0)return;
  RectF b=d.bounds;
  int viewH=orbit?getHeight():Math.max(1,getHeight()-host.dp(44));
  base=orbit?.86f*Math.min(getWidth(),getHeight())/(float)Math.hypot(b.width(),b.height()):
       .89f*Math.min(getWidth()/b.width(),viewH/b.height());
  zoom=base;tx=getWidth()/2f-(orbit?0:b.centerX()*zoom);ty=viewH/2f-(orbit?0:b.centerY()*zoom);invalidate();
 }
 void focus(Part p){
  part=p;selection=null;area=false;host.ref=p.ref;
  zoom=!d.pcb?Math.max(base,.76f*Math.min(getWidth()/Math.max(14,p.box.width()),(getHeight()-host.dp(50))/Math.max(14,p.box.height()))):Math.max(base,Math.min(getWidth(),getHeight())/Math.max(14f,Math.max(p.box.width(),p.box.height())*2.7f));
  tx=getWidth()/2f-p.box.centerX()*zoom;ty=getHeight()/2f-p.box.centerY()*zoom;invalidate();host.status();
 }
 protected void onSizeChanged(int w,int h,int ow,int oh){fit();if(d!=null&&part!=null&&!orbit)focus(part);}
 float wx(float x){return (x-tx)/zoom;}
 float wy(float y){return (y-ty)/zoom;}
 void select(float x,float y){
  for(Map.Entry<RectF,String> link:d.sheets.entrySet())if(link.getKey().contains(x,y)){host.sheet(link.getValue(),d.sheetIds.get(link.getKey()));return;}
  if(refs!=null&&pcbMode!=2){
   Part hit=refs.hit(x,y);
   if(hit!=null){part=hit;host.ref=hit.ref;selection=null;return;}
  }
  float best=Float.MAX_VALUE;part=null;
  for(Part p:d.parts){
   if(p.ref.isEmpty())continue;
   RectF b=p.box;float dx=Math.max(0,Math.abs(b.centerX()-x)-b.width()/2),dy=Math.max(0,Math.abs(b.centerY()-y)-b.height()/2);
   float dist=(float)Math.hypot(dx,dy);
   float score=dist*10+(float)Math.hypot(b.centerX()-x,b.centerY()-y)+.1f*(b.width()+b.height());
   if(dist*zoom<host.dp(10)&&score<best){best=score;part=p;}
  }
  host.ref=part==null?"":part.ref;
  selection=part==null?new RectF(x,y,x,y):null;
 }
 public boolean onTouchEvent(MotionEvent e){
  if(d==null||host.busy)return true;
  float x=e.getX(),y=e.getY();int action=e.getActionMasked();
  if(action==0){multi=moved=false;downX=lastX=x;downY=lastY=y;start=e.getEventTime();}
  if(!area)gesture.onTouchEvent(e);
  pinch.onTouchEvent(e);
  if(e.getPointerCount()>1){
   if(!multi&&area){selection=null;area=false;host.status();}
   multi=true;
   float fx=(x+e.getX(1))/2,fy=(y+e.getY(1))/2;
   if(action==2){tx+=fx-lastX;ty+=fy-lastY;}
   lastX=fx;lastY=fy;invalidate();return true;
  }
  if(multi)return true;
  if(action==2||action==1){
   if(Math.hypot(x-downX,y-downY)>host.dp(5))moved=true;
   if(area){
    part=null;host.ref="";selection=new RectF(wx(downX),wy(downY),wx(x),wy(y));selection.sort();
    if(action==1)area=false;
   }else if(moved){
    if(orbit){yaw+=(x-lastX)/host.density*.52f;tilt=Math.max(0,Math.min(180,tilt+(y-lastY)/host.density*.55f));}
    else {tx+=x-lastX;ty+=y-lastY;}
   }else if(action==1&&!orbit){
    if(e.getEventTime()-start>450){selection=new RectF(wx(x),wy(y),wx(x),wy(y));part=null;host.ref="";}
    else select(wx(x),wy(y));
   }
   if(action==1)host.status();
   lastX=x;lastY=y;invalidate();
  }
  return true;
 }
 void paint(int color,float w){
  pen.setColor(color);pen.setStyle(w==0?Paint.Style.FILL:Paint.Style.STROKE);pen.setStrokeWidth(w);
 }
 void drawItem(Canvas c,Item t,int col){
  if(t.path!=null){
   paint(col,t.w==0?0:Math.max(.92f/zoom,t.w));c.drawPath(t.path,pen);
  }else if(t.w*zoom>3){
   paint(col,0);pen.setTextSize(48);
   c.save();c.translate(t.x,t.y);c.rotate(t.angle);c.scale(t.w/48,t.w/48);c.drawText(t.label,0,16,pen);c.restore();
  }
 }
 protected void onDraw(Canvas c){
  if(d==null||zoom<=0)return;
  c.save();c.translate(tx,ty);c.scale(zoom,zoom);
  if(orbit){render(c);c.restore();return;}
  RectF clip=new RectF(wx(0),wy(0),wx(getWidth()),wy(getHeight()));
  float step=d.pcb?1:2.54f;
  while(step*zoom<host.dp(18))step*=2;
  paint(0xff293949,host.dp(1.3f)/zoom);
  for(int i=0;i<100;i++){
   float x=((float)Math.floor(clip.left/step)+i)*step;if(x>clip.right)break;
   for(int j=0;j<180;j++){float y=((float)Math.floor(clip.top/step)+j)*step;if(y>clip.bottom)break;c.drawPoint(x,y,pen);}
  }
  boolean adaptive=labels!=null&&labelMode!=2;
  for(Item t:d.items)if((refs==null||pcbMode==2||t.role!=Item.Role.REF)&&(!adaptive||t.path!=null)&&RectF.intersects(clip,t.box)&&d.visible(t.layer))drawItem(c,t,t.color);
  if(adaptive)labels.draw(c,clip,zoom,host.density,labelMode,part);
  if(part!=null||selection!=null){
   RectF b=new RectF(part==null?selection:part.box);
   float a=host.dp(5)/zoom;
   if(part!=null)b.inset(-a,-a);
   paint(0x25ffca65,0);c.drawRect(b,pen);
   c.save();
   if(adaptive&&!b.isEmpty())labels.protectText(c,b,a*.3f);
   if(part!=null&&adaptive){
    // Leave wires and nearby lettering clear between the selection corners.
    float arm=Math.min(a*2,Math.min(b.width(),b.height())*.26f);
    paint(GOLD,a*.4f);
    for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
     float x=i<0?b.left:b.right,y=j<0?b.top:b.bottom;
     c.drawLine(x,y,x-arm*i,y,pen);c.drawLine(x,y,x,y-arm*j,pen);
    }
   }else{paint(GOLD,a*.4f);c.drawRect(b,pen);}
   c.restore();
   if(b.isEmpty()){
    float x=b.left,y=b.top;c.drawCircle(x,y,2*a,pen);c.drawLine(x-3*a,y,x+3*a,y,pen);c.drawLine(x,y-3*a,x,y+3*a,pen);
   }
  }
  if(refs!=null&&pcbMode!=2)refs.draw(c,clip,zoom,host.density,pcbMode,part);
  c.restore();measurements(c);
 }
 void measurements(Canvas c){
  float unit=1;
  while(unit*zoom>host.dp(86))unit/=2;
  while(unit*zoom<host.dp(43))unit*=2;
  float x=host.dp(16),y=getHeight()-host.dp(16),len=unit*zoom;
  paint(0xdd0d1721,0);c.drawRoundRect(x-host.dp(8),y-host.dp(30),x+len+host.dp(8),y+host.dp(9),host.dp(5),host.dp(5),pen);
  paint(Main.MUTED,host.dp(1));c.drawLine(x,y,x+len,y,pen);
  for(int i=0;i<=4;i++)c.drawLine(x+i*len/4,y,x+i*len/4,y-host.dp(i%2==0?6:3),pen);
  paint(Main.WHITE,0);pen.setTextSize(host.dp(11));pen.setTypeface(Typeface.DEFAULT);
  String value=unit>=1?((int)unit)+" mm":Main.fmt("%.3f",unit).replaceFirst("0+$","")+" mm";
  c.drawText(value,x+len/2,y-host.dp(11),pen);
  x=getWidth()-host.dp(14);
  if(d.pcb)for(String l:d.layers)if(l.endsWith(".Cu")&&d.visible(l)){
   float w=pen.measureText(l)+host.dp(26);if(x-w<host.dp(126))break;
   paint(0xed172937,0);c.drawRoundRect(x-w,y-host.dp(21),x,y+host.dp(5),host.dp(5),host.dp(5),pen);
   paint(color(l),0);c.drawCircle(x-w+host.dp(9),y-host.dp(8),host.dp(3.2f),pen);
   paint(Main.WHITE,0);c.drawText(l,x-w/2+host.dp(5),y-host.dp(4),pen);x-=w+host.dp(5);
  }
  pen.setTypeface(Typeface.MONOSPACE);
 }
 // Orthographic projection. Each top surface is offset by its physical height.
 float sn,cs,ct,st;
 float[] project(float x,float y,float z){
  x-=d.bounds.centerX();y-=d.bounds.centerY();
  return new float[]{cs*x-sn*y,(sn*x+cs*y)*ct-z*st};
 }
 void quad(Canvas c,int color,float[]... q){
  Path p=new Path();p.moveTo(q[0][0],q[0][1]);for(int i=1;i<q.length;i++)p.lineTo(q[i][0],q[i][1]);p.close();paint(color,0);c.drawPath(p,pen);
 }
 void block(Canvas c,RectF b,float z,float h,int color){
  float[][] low=new float[4][],high=new float[4][];
  for(int i=0;i<4;i++){
   float x=i==0||i==3?b.left:b.right,y=i<2?b.top:b.bottom;
   low[i]=project(x,y,z);high[i]=project(x,y,z+h);
  }
  for(int i=0;i<4;i++){
   int j=(i+1)%4;
   if((low[j][0]-low[i][0])*h*ct<=0)quad(c,i%2==0?0xff273441:0xff16232b,low[i],low[j],high[j],high[i]);
  }
  quad(c,color,high);
 }
 void render(Canvas c){
  sn=(float)Math.sin(Math.toRadians(yaw));cs=(float)Math.cos(Math.toRadians(yaw));
  ct=(float)Math.cos(Math.toRadians(tilt));st=(float)Math.sin(Math.toRadians(tilt));
  boolean back=ct<0;float sign=back?-1:1;
  block(c,d.bounds,-sign*1.6f,sign*1.6f,0xff116a57);
  c.save();Matrix m=new Matrix();m.setValues(new float[]{cs,-sn,0,sn*ct,cs*ct,0,0,0,1});
  c.concat(m);c.translate(-d.bounds.centerX(),-d.bounds.centerY());
  String side=back?"B.":"F.";
  for(Item t:d.items){
   if(t.layer.equals(side+"Cu")||t.layer.equals("*.Cu"))drawItem(c,t,t.pad?GOLD:t.color==0xff0a131c?t.color:0xff20866c);
   if(t.layer.equals(side+"SilkS"))drawItem(c,t,0xffeef8ef);
  }
  c.restore();
  ArrayList<Part> sorted=new ArrayList<>(d.parts);
  sorted.sort(Comparator.comparingDouble(p->p.x*sn+p.y*cs));
  for(Part p:sorted){
   if(!p.layer.startsWith(side)||p.type.contains("MountingHole")||p.ref.startsWith("TP"))continue;
   RectF b=new RectF(p.box);b.inset(.13f*b.width(),.13f*b.height());
   float h=Math.min(5,Math.min(b.width(),b.height())*.6f+.35f);
   block(c,b,0,sign*h,p==part?GOLD:p.ref.startsWith("C")?0xffcc995d:p.ref.startsWith("J")?0xffafbfc9:0xff405060);
  }
 }
}
