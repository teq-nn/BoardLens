package app.boardlens;
import android.graphics.*;
import android.graphics.drawable.Drawable;

class Tools extends Drawable {
 final String tool;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 Tools(String tool){this.tool=tool;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(Main.WHITE);}
 public void draw(Canvas c){
  c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);
  switch(tool){
   case "Fit":
    for(int i=0;i<4;i++){c.drawLine(3,3,9,3,p);c.drawLine(3,3,3,9,p);c.rotate(90,12,12);}
    c.drawCircle(12,12,2,p);break;
   case "Find":c.drawCircle(10,10,7,p);c.drawLine(15,15,21,21,p);break;
   case "Area":
    for(int i=0;i<4;i++){c.drawRect(2,2,6,6,p);c.drawLine(6,4,10,4,p);c.drawLine(14,4,18,4,p);c.rotate(90,12,12);}break;
   case "Layers":
    Path path=new Path();path.moveTo(2,7);path.lineTo(12,2);path.lineTo(22,7);path.lineTo(12,12);path.close();c.drawPath(path,p);
    for(int y=12;y<=17;y+=5){c.drawLine(2,y,12,y+5,p);c.drawLine(12,y+5,22,y,p);}break;
   case "Labels":
    c.drawLine(2,5,14,5,p);c.drawLine(8,5,8,20,p);c.drawLine(13,11,22,11,p);c.drawLine(17.5f,11,17.5f,20,p);break;
   case "Files":
    Path f=new Path();f.moveTo(2,5);f.lineTo(9,5);f.lineTo(12,8);f.lineTo(22,8);f.lineTo(22,20);f.lineTo(2,20);f.close();c.drawPath(f,p);c.drawLine(2,11,22,11,p);break;
  }
  c.restore();
 }
 public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 public void setAlpha(int a){p.setAlpha(a);}
 public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
}
