package app.boardlens;
import android.graphics.*;
import java.util.*;

class Design {
 static class N {
  String k="";
  List<String> a=new ArrayList<>();
  List<N> c=new ArrayList<>();
  String s(int i){return i<a.size()?a.get(i):"";}
  float f(int i){try{float v=Float.parseFloat(s(i));return Float.isFinite(v)?v:0;}catch(Exception e){return 0;}}
  N n(String key){for(N v:c)if(v.k.equals(key))return v;return EMPTY;}
  String g(String key){return n(key).s(0);}
  boolean has(String key){return n(key)!=EMPTY;}
  boolean hide(){return a.contains("hide")||has("hide")&&!g("hide").equals("no");}
  String prop(String key){for(N v:c)if((v.k.equals("property")||v.k.equals("fp_text"))&&v.s(0).equalsIgnoreCase(key))return v.s(1);return "";}
 }
 static final N EMPTY=new N();
 static class Reader {
  String str; int i,count;
  Reader(String s){str=s;}
  char peek(){
   while(i<str.length()&&(str.charAt(i)<=32||str.charAt(i)=='\ufeff'))i++;
   return str.charAt(i);
  }
  String token(){
   int start=i;
   if(str.charAt(i)=='"'){
    i++;StringBuilder b=new StringBuilder();
    while(true){
     char ch=str.charAt(i++);
     if(ch=='"')return b.toString();
     if(ch=='\\'){ch=str.charAt(i++);if(ch=='n')ch='\n';}
     b.append(ch);
    }
   }
   while(i<str.length()&&str.charAt(i)>32&&str.charAt(i)!=')'&&str.charAt(i)!='(')i++;
   return str.substring(start,i);
  }
  N read(int depth){
   if(depth>100||++count>1200000||peek()!='(')throw new IllegalArgumentException("Invalid or oversized KiCad file");
   i++;peek();N v=new N();v.k=token();
   while(peek()!=')'){if(peek()=='(')v.c.add(read(depth+1));else v.a.add(token());}
   i++;return v;
  }
 }
 static class Part {
  String ref,value,type,layer,link;float refHeight=1.2f;float x,y,angle;RectF box=new RectF();
  Part(N n){
   N at=n.n("at");x=at.f(0);y=at.f(1);angle=at.f(2);
   link=n.g("path");ref=n.prop("Reference");value=n.prop("Value");layer=n.g("layer");type=n.has("lib_id")?n.g("lib_id"):n.s(0);
  }
 }
 static class Item {
  Path path;RectF box=new RectF();String layer,label;float w,x,y,angle;int color;
  boolean pad;
  PinLabel pin;
  enum Role { REF, VALUE, NET, PIN, NUMBER, NOTE, SHEET }
  Role role=Role.NOTE;
  Part owner;
  float ax,ay,dx,dy,font;
  void anchor(Role role,Part owner,float ax,float ay,float dx,float dy,float font){
   this.role=role;this.owner=owner;this.ax=ax;this.ay=ay;this.dx=dx;this.dy=dy;this.font=font;
  }
 }
 Map<RectF,String> sheetIds=new HashMap<>();
 Map<RectF,String> sheets=new LinkedHashMap<>();
 ArrayList<Item> items=new ArrayList<>();
 ArrayList<Part> parts=new ArrayList<>();
 LinkedHashSet<String> layers=new LinkedHashSet<>();
 HashSet<String> hidden=new HashSet<>();
 RectF bounds=new RectF(),edge=new RectF();
 boolean pcb;
 String file;
 static final int WIRE=0xff52dcad,SYM=0xffffbe80,TXT=0xffb5ddff,GOLD=0xffffca65;
 static int color(String l){
  switch(l){
   case "F.Cu":return 0xfff36c68;
   case "B.Cu":return 0xff589bff;
   case "Edge.Cuts":return 0xffffda68;
   case "F.SilkS":return 0xffecf6fa;
   case "B.SilkS":return 0xffb794fc;
   case "*.Cu":return GOLD;
   default:return Color.HSVToColor(new float[]{Math.abs(l.hashCode()%360),.52f,.9f});
  }
 }
 boolean visible(String layer){
  if(!layer.startsWith("*."))return !hidden.contains(layer);
  for(String l:layers)if(l.endsWith(layer.substring(1))&&!hidden.contains(l))return true;
  return false;
 }
 Item add(Path path,Matrix m,String layer,float w,int col){
  if(path.isEmpty())return null;
  Item t=new Item();t.path=path;t.layer=layer;t.w=w;t.color=col;
  if(m!=null)path.transform(m);
  path.computeBounds(t.box,true);
  float margin=Math.max(w/2,.01f);t.box.inset(-margin,-margin);
  if(layer.equals("Edge.Cuts"))edge.union(t.box);
  bounds.union(t.box);items.add(t);
  if(pcb&&!layer.startsWith("*."))layers.add(layer);
  return t;
 }
 Item label(String s,float x,float y,float h,String l,int col,float angle){
  if(s.isEmpty())return new Item();
  Item t=new Item();t.label=s;t.layer=l;t.color=col;t.w=h;t.x=x;t.y=y;t.angle=angle;
  float r=h*s.length()*.5f+h;t.box.set(x-r,y-r,x+r,y+r);items.add(t);
  if(pcb)layers.add(l);return t;
 }
 static float[] map(Matrix m,N a){float[] xy={a.f(0),a.f(1)};if(m!=null)m.mapPoints(xy);return xy;}
 void shape(N n,Matrix m,String layer,int col){
  N a=n.n("start"),b=n.n("end"),mid=n.n("mid");
  float x=a.f(0),y=a.f(1),u=b.f(0),v=b.f(1);
  float w=Math.max(n.n("width").f(0),n.n("stroke").n("width").f(0));
  if(w==0)w=.15f;
  Path p=new Path();
  switch(n.k.startsWith("gr_")||n.k.startsWith("fp_")?n.k.substring(3):n.k){
   case "wire":case "bus":case "polyline":case "poly":case "polygon":case "filled_polygon":
    boolean first=true;
    for(N q:n.n("pts").c)if(q.k.equals("xy")){
     if(first)p.moveTo(q.f(0),q.f(1));else p.lineTo(q.f(0),q.f(1));first=false;
    }
    if(n.k.endsWith("poly")||n.k.endsWith("polygon"))p.close();
    if(n.k.equals("filled_polygon")){w=0;col=(col&0xffffff)|0x77000000;}
    if(n.k.equals("bus"))w=.45f;
    break;
   case "line":case "segment":p.moveTo(x,y);p.lineTo(u,v);break;
   case "rect":case "rectangle":p.addRect(Math.min(x,u),Math.min(y,v),Math.max(x,u),Math.max(y,v),Path.Direction.CW);break;
   case "circle":
    N center=n.n("center");x=center.f(0);y=center.f(1);
    p.addCircle(x,y,n.has("radius")?n.n("radius").f(0):(float)Math.hypot(u-x,v-y),Path.Direction.CW);break;
   case "arc":
    float h=mid.f(0)-x,j=mid.f(1)-y,k=u-x,l=v-y,d=2*(h*l-j*k);
    if(Math.abs(d)<1e-8)return;
    float cx=((h*h+j*j)*l-(k*k+l*l)*j)/d,cy=((k*k+l*l)*h-(h*h+j*j)*k)/d;
    float r=(float)Math.hypot(cx,cy),start=(float)Math.toDegrees(Math.atan2(-cy,-cx));
    float sweep=((float)Math.toDegrees(Math.atan2(l-cy,k-cx))-start+360)%360;
    p.addArc(x+cx-r,y+cy-r,x+cx+r,y+cy+r,start,d>0?sweep:sweep-360);break;
   default:return;
  }
  if(n.g("fill").equals("yes")||n.g("fill").equals("solid"))w=0;
  add(p,m,layer,w,col);
 }
 float size(N n){return Math.max(.7f,n.n("effects").n("font").n("size").f(0))*1.28f;}
 void finish(Part p){
  if(p.box.isEmpty())p.box.set(p.x-1,p.y-1,p.x+1,p.y+1);
  bounds.union(p.box);parts.add(p);
 }
 void pad(N n,Matrix m,Part part){
  N at=n.n("at");float[] xy=map(m,at);
  float a=n.n("size").f(0)/2,b=m==null?a:n.n("size").f(1)/2;
  String layer=m==null?"*.Cu":n.n("layers").s(0);
  float r=n.s(2).equals("roundrect")?2*Math.min(a,b)*n.n("roundrect_rratio").f(0):n.s(2).equals("rect")?0:Math.min(a,b);
  Path path=new Path();path.addRoundRect(-a,-b,a,b,r,r,Path.Direction.CW);
  Matrix tr=new Matrix();tr.setRotate(-at.f(2));tr.postTranslate(xy[0],xy[1]);
  Item t=add(path,tr,layer,0,color(layer));if(t==null)return;t.pad=true;
  if(part!=null){
   part.box.union(t.box);
   String caption=PinLabel.caption(n);
   if(!caption.isEmpty())t.pin=new PinLabel(caption,2*a,2*b,-at.f(2));
  }
  N drill=n.n("drill");float rad=drill.f(drill.s(0).equals("oval")?1:0)/2;
  if(rad>0){Path hole=new Path();hole.addCircle(xy[0],xy[1],rad,Path.Direction.CW);add(hole,null,layer,0,0xff0a131c);}
 }
 void board(N root){
  layers.add("F.Cu");layers.add("B.Cu");
  for(N n:root.c){
   String l=n.g("layer");
   switch(n.k){
    case "footprint":case "module":
     Part part=new Part(n);Matrix m=new Matrix();m.setRotate(-part.angle);m.postTranslate(part.x,part.y);
     for(N t:n.c){
      String layer=t.g("layer");
      if(t.k.equals("pad")){pad(t,m,part);continue;}
      if(t.k.equals("property")||t.k.equals("fp_text")){
       boolean reference=t.s(0).equalsIgnoreCase("Reference")||t.s(1).equals("$"+"{REFERENCE}")||t.s(1).equals("%R");
       if(reference)part.refHeight=size(t);
       if(t.hide()||t.n("effects").hide()||!t.has("at"))continue;
       float[] xy=map(m,t.n("at"));
       Item text=label(reference?part.ref:t.s(1),xy[0],xy[1],size(t),layer,color(layer),-t.n("at").f(2));
       if(reference){text.owner=part;text.role=Item.Role.REF;}
      }else if(t.k.startsWith("fp_")){
       int before=items.size();shape(t,m,layer,color(layer));
       if(items.size()>before)part.box.union(items.get(before).box);
      }
     }
     finish(part);break;
    case "via":pad(n,null,null);break;
    case "zone":
     for(N poly:n.c)if(poly.k.equals("filled_polygon")||poly.k.equals("polygon")&&!n.has("filled_polygon")){
      String z=poly.has("layer")?poly.g("layer"):l;shape(poly,null,z,color(z));
     }break;
    case "gr_text":label(n.s(0),n.n("at").f(0),n.n("at").f(1),size(n),l,color(l),-n.n("at").f(2));break;
    default:if(!l.isEmpty())shape(n,null,l,color(l));
   }
  }
  for(String l:layers)if(l.startsWith("In")&&l.endsWith(".Cu")||l.startsWith("B.Silk")||l.endsWith(".User")||l.contains("Mask")||l.contains("CrtYd")||l.contains("Fab")||l.contains("Paste"))hidden.add(l);
  items.sort(Comparator.comparingInt(t->(t.color>>>24)<255?0:t.layer.equals("B.Cu")?1:t.layer.equals("F.Cu")?2:t.layer.equals("*.Cu")?3:4));
  if(edge.width()>1&&edge.height()>1)bounds.set(edge);
 }
 void schematic(N root){
  Map<String,N> lib=new HashMap<>();
  for(N n:root.n("lib_symbols").c)lib.put(n.s(0),n);
  for(N n:root.c){
   N at=n.n("at");float x=at.f(0),y=at.f(1);
   switch(n.k){
    case "symbol":
     Part part=new Part(n);
     Matrix m=new Matrix();m.setScale(n.g("mirror").equals("y")?-1:1,n.g("mirror").equals("x")?1:-1);
     m.postRotate(-part.angle);m.postTranslate(x,y);
     N def=lib.getOrDefault(part.type,EMPTY);
     int before=items.size();
     for(N unit:def.c)if(unit.k.equals("symbol")){
      String[] suffix=unit.s(0).split("_");int len=suffix.length;
      if(len>=3&&(!suffix[len-2].equals("0")&&!suffix[len-2].equals(n.has("unit")?n.g("unit"):"1")||suffix[len-1].equals("2")&&!n.g("convert").equals("2")))continue;
      for(N t:unit.c){
       if(!t.k.equals("pin")){shape(t,m,"",SYM);continue;}
       if(t.hide())continue;
       N pos=t.n("at");float lenPin=t.n("length").f(0);
       double theta=Math.toRadians(pos.f(2));
       float dx=(float)Math.cos(theta),dy=(float)Math.sin(theta);
       float u=pos.f(0),v=pos.f(1);
       Path p=new Path();p.moveTo(u,v);p.lineTo(u+lenPin*dx,v+lenPin*dy);add(p,m,"",.15f,SYM);
       float[] pts={u,v,u+lenPin*dx,v+lenPin*dy};m.mapPoints(pts);
       dx=(pts[2]-pts[0])/Math.max(.01f,lenPin);dy=(pts[3]-pts[1])/Math.max(.01f,lenPin);
       boolean vert=Math.abs(dy)>.5;
       if(!def.n("pin_numbers").hide())label(t.g("number"),(pts[0]+pts[2])/2-(vert?.65f:0),(pts[1]+pts[3])/2-(vert?0:.65f),1,"",TXT,vert?-90:0)
        .anchor(Item.Role.NUMBER,part,(pts[0]+pts[2])/2,(pts[1]+pts[3])/2,vert?-1:0,vert?0:-1,size(t.n("number")));
       String name=t.g("name");float off=.55f+name.length()*.34f;
       if(!name.equals("~")&&!def.n("pin_names").hide())label(name,pts[2]+dx*off,pts[3]+dy*off,1.08f,"",SYM,vert?-90:0)
        .anchor(Item.Role.PIN,part,pts[2],pts[3],dx,dy,size(t.n("name")));
      }
     }
     for(int i=before;i<items.size();i++)if(items.get(i).path!=null)part.box.union(items.get(i).box);
     finish(part);
     for(N t:n.c)if(t.k.equals("property")&&!t.hide()&&!t.n("effects").hide()&&t.has("at")){
      N z=t.n("at");Item field=label(t.s(1),z.f(0),z.f(1),size(t),"",t.s(0).equals("Reference")?GOLD:TXT,-z.f(2));
      field.owner=part;
      if(t.s(0).equals("Reference"))field.role=Item.Role.REF;
      if(t.s(0).equals("Value"))field.role=Item.Role.VALUE;
     }
     break;
    case "junction":Path p=new Path();p.addCircle(x,y,Math.max(.45f,n.n("diameter").f(0)/2),Path.Direction.CW);add(p,null,"",0,WIRE);break;
    case "no_connect":Path cross=new Path();cross.moveTo(x-.5f,y-.5f);cross.lineTo(x+.5f,y+.5f);cross.moveTo(x+.5f,y-.5f);cross.lineTo(x-.5f,y+.5f);add(cross,null,"",.16f,TXT);break;
    case "text":case "label":case "global_label":case "hierarchical_label":
     float ang=at.f(2),h=size(n),off=n.k.equals("text")?0:n.s(0).length()*h*.31f;
     if(n.k.equals("text")){
      N justify=n.n("effects").n("justify");
      off=(justify.a.contains("left")?1:justify.a.contains("right")?-1:0)*n.s(0).length()*h*.30f;
      bounds.union(x-0.1f,y-h,x+.1f,y+h);
     }
     Item text=label(n.s(0),x+(float)Math.cos(Math.toRadians(ang))*off,y-(float)Math.sin(Math.toRadians(ang))*off-h*.5f,h,"",TXT,-ang%180);
     float vx=(float)Math.cos(Math.toRadians(ang)),vy=-(float)Math.sin(Math.toRadians(ang));
     if(!n.k.equals("text"))text.anchor(Item.Role.NET,null,x,y,vx,vy,h);
     else text.anchor(Item.Role.NOTE,null,x,y,vx*Math.signum(off),vy*Math.signum(off),h);
     break;
    case "sheet":
     float w=n.n("size").f(0),height=n.n("size").f(1);
     Path sheet=new Path();sheet.addRect(x,y,x+w,y+height,Path.Direction.CW);add(sheet,null,"",.25f,TXT);
     String target=n.prop("Sheetfile");
     if(!target.isEmpty()){RectF bounds=new RectF(x,y,x+w,y+height);sheets.put(bounds,target);sheetIds.put(bounds,n.g("uuid"));}
     for(N t:n.c){
      N pos=t.n("at");float px=pos.f(0),py=pos.f(1);
      if(t.k.equals("property")&&!t.hide()&&!t.n("effects").hide()&&t.has("at")){
       boolean name=t.s(0).equalsIgnoreCase("Sheetname");
       float font=size(t);
       label(t.s(1),px+font*.30f*t.s(1).length(),py+(name?-.5f:.5f)*font,font,"",name?GOLD:TXT,0).anchor(Item.Role.SHEET,null,px,py,1,0,font);
      }else if(t.k.equals("pin")){
       float direction=px<x+w/2?1:-1;
       label(t.s(0),px+direction*(1+t.s(0).length()*.48f),py,1.6f,"",WIRE,0).anchor(Item.Role.PIN,null,px,py,direction,0,size(t));
      }
     }
     break;
    default:shape(n,null,"",n.k.equals("wire")?WIRE:TXT);
   }
  }
 }
 Design(String file,String data){this(file,data,null);}
 Design(String file,String data,String instance){
  this.file=file;N root=new Reader(data).read(0);pcb=root.k.equals("kicad_pcb");
  if(!pcb&&instance!=null){
   for(N n:root.c)if(n.k.equals("symbol")){
    String ref=new SheetIndex.Symbol(n).at(instance);
    for(N field:n.c)if(field.k.equals("property")&&field.s(0).equals("Reference")&&field.a.size()>1)field.a.set(1,ref);
   }
  }
  if(pcb)board(root);else if(root.k.equals("kicad_sch"))schematic(root);else throw new IllegalArgumentException("Expected a KiCad schematic or board");
  if(bounds.isEmpty()&&!pcb)throw new IllegalArgumentException("No supported geometry in "+file);
 }
 Part find(String ref){for(Part p:parts)if(!ref.isEmpty()&&p.ref.equalsIgnoreCase(ref))return p;return null;}
}
