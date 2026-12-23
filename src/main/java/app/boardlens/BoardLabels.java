package app.boardlens;

import android.graphics.*;
import java.util.*;
import static app.boardlens.Design.*;

/** Readable footprint identities independent of the manufactured silkscreen. */
final class BoardLabels {
 static class Tag {
  Part part;
  RectF area=new RectF();
  float width,size;
  boolean shown;
  Tag(Part part,Paint paint){this.part=part;width=paint.measureText(part.ref)/64;}
 }
 static class Pin {
  final Item pad;
  final float width;
  Pin(Item pad,Paint pen){this.pad=pad;width=pen.measureText(pad.pin.text)/64;}
 }
 final ArrayList<Pin> pins=new ArrayList<>();
 final Design board;
 final ArrayList<Tag> tags=new ArrayList<>();
 final Labels.Grid occupied=new Labels.Grid(),blocked=new Labels.Grid(),tracks=new Labels.Grid();
 final HashSet<String> hidden=new HashSet<>();
 final RectF candidate=new RectF();
 final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
 Part selected;
 int step=Integer.MIN_VALUE,lastMode;
 float unit;
 BoardLabels(Design d){
  board=d;
  pen.setTextSize(64);pen.setTextAlign(Paint.Align.CENTER);
  pen.setTypeface(Typeface.create("sans-serif-medium",0));
  for(Item t:d.items)if(t.pin!=null)pins.add(new Pin(t,pen));
  for(Part p:d.parts)if(!p.ref.isEmpty()&&!p.ref.equals("~"))tags.add(new Tag(p,pen));
  tags.sort(Comparator.comparingDouble(t->-t.part.box.width()*t.part.box.height()));
  rebuild();
 }
 void rebuild(){
  blocked.clear();tracks.clear();
  hidden.clear();hidden.addAll(board.hidden);
  for(Item t:board.items){
   if(!board.visible(t.layer))continue;
   if(t.pad||t.color==0xff0a131c){blocked.put(t.box);continue;}
   if(t.path==null){
    if(t.role!=Item.Role.REF){
     float w=t.label.length()*t.w*.32f,h=t.w*.55f;
     if(Math.abs(t.angle%180)==90){float temp=h;h=w;w=temp;}
     blocked.put(new RectF(t.x-w,t.y-h,t.x+w,t.y+h));
    }
   }else if(t.w>0&&(t.layer.endsWith(".Cu")||t.layer.equals("Edge.Cuts"))){
    if(Math.min(t.box.width(),t.box.height())<=t.w+.01f){tracks.put(t.box);continue;}
    float[] points=t.path.approximate(.12f);
    float r=t.w*.5f+.06f;
    for(int j=3;j<points.length;j+=3){
     float x=points[j-2],y=points[j-1],dx=points[j+1]-x,dy=points[j+2]-y;
     int count=Math.max(1,Math.min(32,(int)Math.ceil(Math.min(Math.abs(dx),Math.abs(dy)))));
     for(int i=0;i<count;i++){
      RectF b=new RectF(x+dx*i/count,y+dy*i/count,x+dx*(i+1)/count,y+dy*(i+1)/count);
      b.sort();b.inset(-r,-r);tracks.put(b);
     }
    }
   }
  }
  step=Integer.MIN_VALUE;
 }
 boolean offer(Tag tag,float x,float y,float w,float h,boolean force){
  candidate.set(x-w,y-h,x+w,y+h);
  if(!force&&(occupied.hits(candidate)||blocked.hits(candidate)||tracks.hits(candidate)))return false;
  tag.area.set(candidate);occupied.put(tag.area);tag.shown=true;return true;
 }
 void place(Tag tag){
  Part p=tag.part;RectF b=p.box;
  float x=b.centerX(),y=b.centerY();
  float span=Math.max(b.width(),b.height())/unit;
  if(span<7&&p!=selected)return;
  float target=lastMode==1?16:12.5f;
  tag.size=unit*Math.min(target+5,Math.max(target,p.refHeight/unit));
  float w=tag.width*tag.size/2+3*unit,h=.55f*tag.size+2*unit;
  if(offer(tag,x,y,w,h,false))return;
  float gap=1.5f*unit;
  if(offer(tag,x,b.top-h-gap,w,h,false)||offer(tag,x,b.bottom+h+gap,w,h,false))return;
  if(offer(tag,b.left-w-gap,y,w,h,false)||offer(tag,b.right+w+gap,y,w,h,false))return;
  // Dense packages often have a free channel inside the rows of pads.
  if(span>35){
   for(int sign=-1;sign<=1;sign+=2){
    if(b.height()>h*5&&offer(tag,x,y+sign*b.height()*.24f,w,h,false))return;
    if(b.width()>w*5&&offer(tag,x+sign*b.width()*.24f,y,w,h,false))return;
   }
  }
  if(p==selected)offer(tag,x,b.top-h-gap,w,h,true);
 }
 Part hit(float x,float y){
  for(Tag tag:tags)if(tag.shown&&tag.area.contains(x,y))return tag.part;
  return null;
 }
 void draw(Canvas c,RectF clip,float zoom,float density,int mode,Part part){
  if(!hidden.equals(board.hidden))rebuild();
  int key=Math.round((float)(12*Math.log(zoom/density)/Math.log(2)));
  if(key!=step||part!=selected||lastMode!=mode){
   selected=part;step=key;lastMode=mode;unit=(float)Math.pow(2,-key/12.0);
   occupied.clear();
   for(Tag tag:tags){tag.shown=false;if(tag.part==part)place(tag);}
   for(Tag tag:tags)if(tag.part!=part)place(tag);
  }
  float dpPerMm=zoom/density;
  if(dpPerMm>=36){
   pen.setColor(0xff081521);
   for(Pin pin:pins){
    Item pad=pin.pad;
    if(!RectF.intersects(clip,pad.box)||!board.visible(pad.layer))continue;
    float size=pad.pin.size(dpPerMm,pin.width,mode==1?16:13);
    if(size==0)continue;
    c.save();c.translate(pad.box.centerX(),pad.box.centerY());c.rotate(pad.pin.angle);
    c.scale(size/64,size/64);c.drawText(pad.pin.text,0,22,pen);c.restore();
   }
  }
  for(Tag tag:tags){
   if(!tag.shown||!RectF.intersects(clip,tag.area))continue;
   Part p=tag.part;
   float x=tag.area.centerX(),y=tag.area.centerY();
   int fg=p==selected?GOLD:p.layer.startsWith("B.")?TXT:Main.MINT;
   float px=Math.max(p.box.left,Math.min(p.box.right,x)),py=Math.max(p.box.top,Math.min(p.box.bottom,y));
   pen.setColor(fg);pen.setStrokeWidth(unit);
   if(x!=px||y!=py)c.drawLine(px,py,x,y,pen);
   pen.setColor(0xe5101c27);c.drawRoundRect(tag.area,3*unit,3*unit,pen);
   pen.setColor(fg);
   c.save();c.translate(x,y);c.scale(tag.size/64,tag.size/64);c.drawText(p.ref,0,22,pen);c.restore();
  }
 }
}
