package fr.ox.v2;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Pictogrammes du guide, y compris sur les Fire TV sans police d’émojis. */
final class GuideIcon extends Drawable {
    static final int WORLD=0,SEARCH=1,STAR=2,MENU=3,DOWN=4,PLAY=5,GRID=6,STACK=7,TV=8;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final int type;
    GuideIcon(int type,int color,int size){
        this.type=type;p.setColor(color);p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(1.9f);setBounds(0,0,size,size);
        if(type==STAR){
            for(int i=0;i<10;i++){
                double a=(i-2.5)*Math.PI/5;float r=i%2==0?10:4.9f;
                float x=12+(float)Math.cos(a)*r,y=12.5f+(float)Math.sin(a)*r;
                if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
            }
            path.close();
        }else if(type==PLAY){
            path.moveTo(7,4);path.lineTo(20,12);path.lineTo(7,20);path.close();p.setStyle(Paint.Style.FILL);
        }else if(type==DOWN){path.moveTo(6,9);path.lineTo(12,15);path.lineTo(18,9);}
    }
    void color(int c){p.setColor(c);invalidateSelf();}
    @Override public void draw(Canvas c){
        Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);
        switch(type){
            case SEARCH:c.drawCircle(10,10,6.8f,p);c.drawLine(15,15,21,21,p);break;
            case MENU:for(int y=6;y<20;y+=6)c.drawLine(4,y,20,y,p);break;
            case WORLD:
                c.drawCircle(12,12,9.3f,p);c.drawOval(8,3,16,21,p);c.drawLine(3,12,21,12,p);break;
            case GRID:
                for(int x=3;x<=13;x+=10)for(int y=3;y<=13;y+=10)c.drawRoundRect(x,y,x+7,y+7,1.5f,1.5f,p);
                break;
            case STACK:
                c.drawRoundRect(7,3,21,15,2,2,p);c.drawLine(3,8,3,19,p);c.drawLine(3,19,17,19,p);break;
            case TV:
                c.drawRoundRect(2,4,22,17,3,3,p);c.drawLine(8,21,16,21,p);break;
            default:c.drawPath(path,p);
        }
        c.restore();
    }
    @Override public void setAlpha(int a){p.setAlpha(a);}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
