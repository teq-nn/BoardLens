package app.boardlens;

import android.graphics.*;
import java.util.*;
import static app.boardlens.Design.*;
import static app.boardlens.Design.Item.Role.*;

/** Schematic lettering. All placement is in sheet coordinates so panning never reflows text. */
final class Labels {
 private final Paint type=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
 private final ArrayList<Caption> source=new ArrayList<>(),placed=new ArrayList<>();
 private final Grid ink=new Grid(),letters=new Grid();
 private final RectF trial=new RectF();
 private int lastStep=Integer.MIN_VALUE,lastMode;
 private Part lastSelected;
 private float unit;
 private final RectF sheet;

 // A sparse 16 mm grid bounds the cost of testing each candidate on dense sheets.
 static final class Grid {
  final HashMap<Integer,ArrayList<RectF>> cells=new HashMap<>();
  final ArrayList<RectF> large=new ArrayList<>();
  int cell(float x){return Math.max(-32000,Math.min(32000,(int)Math.floor(x/16)));}
  void clear(){cells.clear();large.clear();}
  void put(RectF box){
   int l=cell(box.left),r=cell(box.right),t=cell(box.top),b=cell(box.bottom);
   if((long)(r-l+1)*(b-t+1)>128){large.add(box);return;}
   for(int y=t;y<=b;y++)for(int x=l;x<=r;x++)
    cells.computeIfAbsent((y<<16)^(x&65535),k->new ArrayList<>()).add(box);
  }
  boolean hits(RectF box){
   for(RectF r:large)if(RectF.intersects(r,box))return true;
   int l=cell(box.left),r=cell(box.right),t=cell(box.top),b=cell(box.bottom);
   if((long)(r-l+1)*(b-t+1)>2048)return true;
   for(int y=t;y<=b;y++)for(int x=l;x<=r;x++){
    ArrayList<RectF> list=cells.get((y<<16)^(x&65535));
    if(list!=null)for(int j=0;j<list.size();j++)if(RectF.intersects(list.get(j),box))return true;
   }
   return false;
  }
 }
 static class Caption {
  final Item t;
  final RectF box=new RectF();
  final float width,font,priority;
  float x,y,size,angle;
  Caption(Item t,Paint paint){
   this.t=t;
   width=paint.measureText(t.label)/64f;
   font=t.font>0?t.font:t.w;
   float span=t.owner==null?0:Math.min(t.owner.box.width(),t.owner.box.height());
   switch(t.role){
    case SHEET:priority=120;break;
    case REF:priority=85+Math.min(30,span);break;
    case VALUE:priority=span>15?108:68;break;
    case NET:priority=82;break;
    case PIN:priority=78;break;
    case NUMBER:priority=35;break;
    default:priority=font>=3?110:52+font;
   }
  }
 }
 Labels(Design d){
  sheet=d.bounds;
  type.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  type.setTextAlign(Paint.Align.CENTER);type.setTextSize(64);
  for(Item t:d.items){
   if(t.path==null){source.add(new Caption(t,type));continue;}
   if(t.w==0||Math.min(t.box.width(),t.box.height())<.6f){ink.put(t.box);continue;}
   // A rectangle blocks its outline, not the blank space inside an IC or sheet.
   float[] path=t.path.approximate(.08f);
   float pad=t.w/2+.08f;
   for(int i=3;i<path.length;i+=3){
    if(path[i]==path[i-3])continue;
    RectF segment=new RectF(path[i-2],path[i-1],path[i+1],path[i+2]);
    segment.sort();segment.inset(-pad,-pad);ink.put(segment);
   }
  }
  source.sort((a,b)->Float.compare(b.priority,a.priority));
 }
 boolean accept(Caption cp,float x,float y,float size,float angle){
  float w=cp.width*size/2,h=size*.51f;
  double rad=Math.toRadians(angle);
  float sin=(float)Math.abs(Math.sin(rad)),cos=(float)Math.abs(Math.cos(rad));
  float dx=w*cos+h*sin+.75f*unit,dy=h*cos+w*sin+.75f*unit;
  trial.set(x-dx,y-dy,x+dx,y+dy);
  // Do not inflate notes into the margin beyond the schematic.
  if(cp.t.role==NOTE&&size>cp.font*1.05f&&
     (trial.right>sheet.right+sheet.width()*.055f||trial.left<sheet.left-sheet.width()*.055f))return false;
  if(ink.hits(trial)||letters.hits(trial))return false;
  cp.box.set(trial);cp.x=x;cp.y=y;cp.size=size;cp.angle=angle;
  letters.put(cp.box);placed.add(cp);return true;
 }
 boolean position(Caption cp,float s){
  Item t=cp.t;float a=t.angle,half=cp.width*s/2;
  boolean vertical=Math.abs(a%180)==90;
  float edge=.42f+unit*1.35f;
  if(t.role==PIN||t.role==NET||t.role==SHEET){
   float dist=half+edge;
   float x=t.ax+t.dx*dist,y=t.ay+t.dy*dist;
   if(t.role==SHEET)y=t.ay+Math.signum(t.y-t.ay)*s*.58f;
   if(accept(cp,x,y,s,a))return true;
   if(t.role==NET){
    float delta=s*.57f+edge;
    for(int dir=-1;dir<=1;dir+=2)
     if(accept(cp,x+(vertical?dir*delta:0),y+(vertical?0:dir*delta),s,a))return true;
   }
   return false;
  }
  if(t.role==NUMBER){
   float dist=s*.53f+edge;
   return accept(cp,t.ax+t.dx*dist,t.ay+t.dy*dist,s,a);
  }
  if(t.role==NOTE&&t.owner==null){
   float x=t.ax+t.dx*half,y=t.ay+t.dy*half;
   return accept(cp,x,y,s,a);
  }
  if(t.owner==null)return accept(cp,t.x,t.y,s,a);
  RectF b=t.owner.box;
  // Large symbols often have an unused center. Keep the two identity lines together.
  if((t.role==REF||t.role==VALUE)&&b.width()>24&&b.height()>24&&
     b.width()>2*half+2*s&&b.height()>5*s&&cp.font<unit*11){
   float offset=t.role==REF?-.70f:.70f;
   if(accept(cp,b.centerX(),b.centerY()+offset*s,s,0))return true;
  }
  if(accept(cp,t.x,t.y,s,a))return true;
  // Preserve the side of the component used by KiCad. Never jump to a nearby part.
  float dx=t.x-b.centerX(),dy=t.y-b.centerY();
  if(Math.abs(dx)>Math.abs(dy)){
   float x=b.centerX()+Math.signum(dx)*(b.width()/2+(vertical?s*.55f:half)+edge);
   if(Math.abs(x-t.x)<s*2&&accept(cp,x,t.y,s,a))return true;
  }else{
   float y=b.centerY()+Math.signum(dy)*(b.height()/2+(vertical?half:s*.55f)+edge);
   if(Math.abs(y-t.y)<s*2&&accept(cp,t.x,y,s,a))return true;
  }
  return false;
 }
 void place(Caption cp,int mode){
  Item t=cp.t;
  float nativeSize=cp.font/unit;
  float min=mode==1?13:10.5f;
  float target=mode==1?16:13;
  switch(t.role){
   case REF:target+=1;break;
   case PIN:target-=1;break;
   case NUMBER:target-=2;min-=1;if(nativeSize<4)return;break;
   case NOTE:
    if(cp.font>3)target+=2;
    else if(nativeSize<2.8f&&t.label.length()>16)return;
    break;
   default:break;
  }
  // Suppress details too far from their intended scale. Retain the source hierarchy.
  if((t.role==PIN&&nativeSize<1.6f)||(t.role==NET&&nativeSize<1.4f))return;
  if(t.role==VALUE&&t.owner!=null&&t.owner.box.width()<16&&nativeSize<2.5f)return;
  target+=Math.min(3,Math.max(-1,(cp.font-1.6f)*1.5f));
  float preferred=Math.max(nativeSize,Math.min(target,Math.max(min,nativeSize*1.1f+target*.55f)));
  if(position(cp,preferred*unit))return;
  if(preferred>min+.25f)position(cp,Math.max(min,Math.min(preferred*.84f,nativeSize))*unit);
 }
 // Exclude the lettering touched by the selection border, including nearby power labels.
 void protectText(Canvas c,RectF selection,float margin){
  RectF outer=new RectF(selection),inner=new RectF(selection);
  outer.inset(-margin,-margin);inner.inset(margin,margin);
  for(Caption cp:placed)if(RectF.intersects(outer,cp.box)&&!inner.contains(cp.box))
   c.clipOutRect(cp.box);
 }
 void draw(Canvas c,RectF clip,float zoom,float density,int mode,Part selected){
  // Twelve steps per octave keep the layout stable between small pinch movements.
  int step=Math.round((float)(12*Math.log(zoom/density)/Math.log(2)));
  if(step!=lastStep||mode!=lastMode||selected!=lastSelected){
   unit=(float)Math.pow(2,-step/12.0);
   lastStep=step;lastMode=mode;lastSelected=selected;
   placed.clear();letters.clear();
   if(selected!=null)for(Caption cp:source)if(cp.t.owner==selected)place(cp,mode);
   for(Caption cp:source)if(selected==null||cp.t.owner!=selected)place(cp,mode);
  }
  for(Caption cp:placed){
   if(!RectF.intersects(clip,cp.box))continue;
   type.setColor(cp.t.color);
   c.save();c.translate(cp.x,cp.y);c.rotate(cp.angle);c.scale(cp.size/64,cp.size/64);
   c.drawText(cp.t.label,0,22,type);c.restore();
  }
 }
}
