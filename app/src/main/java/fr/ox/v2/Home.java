package fr.ox.v2;

import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.content.Intent;
import static fr.ox.v2.OxPage.*;

/** Accueil Android natif, utilisable même si le WebView est indisponible. */
final class Home {
    static final String[] features={"Films","Séries","TV en direct"};
    static final String[] shortcuts={"À l’affiche","Animés","Recherche","Ma liste","Historique","Mon lecteur"};
    static final String[] keys={"films","series","tv","home","anime","search","saved","recent","library"};
    static void draw(Hub h,int focus){
        int width=Math.round(h.getResources().getDisplayMetrics().widthPixels/h.getResources().getDisplayMetrics().density);
        boolean wide=width>=570;
        int pad=h.dp(Math.max(16,(width-920)/2));
        h.page.setPadding(pad,h.dp(8),pad,h.dp(16));
        h.heading("EXPLORER");
        View first=null;
        LinearLayout row=null;
        for(int i=0;i<9;i++){
            int cols=wide?3:i<3?1:2;
            if((i<3?i:i-3)%cols==0){
                row=new LinearLayout(h);h.add(row,8);
            }
            final int index=i;
            FrameLayout box=new FrameLayout(h);
            String name=i<3?features[i]:shortcuts[i-3];
            if(i<3){
                box.addView(new Tile(h,i),new FrameLayout.LayoutParams(-1,-1));
                TextView title=h.label(name,wide?21:19,PAPER,true);
                title.setPadding(h.dp(16),0,h.dp(8),h.dp(12));
                box.addView(title,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
            }else{
                TextView title=h.label(name,16,PAPER,true);
                title.setPadding(h.dp(15),h.dp(10),h.dp(24),h.dp(10));
                box.addView(title,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER_VERTICAL));
                TextView next=h.label("›",22,h.accent,false);next.setPadding(0,0,h.dp(13),0);
                box.addView(next,new FrameLayout.LayoutParams(-2,-2,Gravity.END|Gravity.CENTER_VERTICAL));
                box.setMinimumHeight(h.dp(56));
            }
            StateListDrawable g=new StateListDrawable();
            g.addState(new int[]{android.R.attr.state_pressed},h.shape(0x4467ffd2,PAPER));
            g.addState(new int[]{android.R.attr.state_focused},h.shape(i<3?0x17ffffff:0x202effcc,h.accent));
            g.addState(new int[]{},h.shape(0,0));
            box.setBackground(h.shape(0xff172236,0));
            box.setClipToOutline(true);box.setForeground(g);
            box.setFocusable(true);box.setContentDescription(name);
            box.setOnClickListener(v->{
                if(index==8){Hub.session.start();h.startActivity(new Intent(h,Library.class));}
                else h.open(keys[index]);
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,i<3?h.dp(wide?142:90):-2,1);
            if((i<3?i:i-3)%cols!=0)lp.setMarginStart(h.dp(10));
            row.addView(box,lp);
            if(i==0)first=box;
        }
        h.row("Radios et musique","Écouter  ›",false,v->{Hub.session.start();h.startActivity(new Intent(h,AudioDesk.class));});
        h.row("YouTube","Parcourir  ›",false,v->{Hub.session.start();TvPortal.launch(h);});
        View settings=h.row("Réglages", "Image et mises à jour  ›",false,v->{h.settings=true;h.render(-1);});
        (focus==-2?settings:first).requestFocus();
        h.scroll.post(()->{if(focus!=-2)h.scroll.scrollTo(0,0);});
    }
    static class Tile extends View {
        final int type;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int[][] colors={{0xff103f47,0xff0f806f},{0xff1a2751,0xff395eb0},{0xff37214f,0xff91487a}};
        Tile(Hub h,int type){super(h);this.type=type;}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),s=Math.min(w/200,h/118);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0,h,w,0,colors[type][0],colors[type][1],Shader.TileMode.CLAMP));
            c.drawRect(0,0,w,h,p);p.setShader(null);
            c.save();c.translate(w-54*s,42*s);c.scale(s,s);
            p.setStrokeWidth(1.2f);p.setStyle(Paint.Style.STROKE);p.setColor(0x20ffffff);
            for(int i=0;i<12;i++)c.drawCircle(0,0,41+i*8,p);
            p.setColor(0xf4ffffff);p.setStrokeWidth(3.2f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            if(type==0){
                c.rotate(-12);c.drawRoundRect(-26,-19,26,19,4,4,p);
                c.drawLine(-16,-19,-16,19,p);c.drawLine(16,-19,16,19,p);
                for(int i=-10;i<=10;i+=10){c.drawLine(-26,i,-16,i,p);c.drawLine(16,i,26,i,p);}
            }else if(type==1){
                c.drawRoundRect(-26,-10,26,21,4,4,p);c.drawLine(-20,-17,20,-17,p);c.drawLine(-14,-24,14,-24,p);
            }else{
                p.setStyle(Paint.Style.FILL);c.drawCircle(0,0,6,p);p.setStyle(Paint.Style.STROKE);
                for(int i=14;i<32;i+=9)for(int j:new int[]{-38,142})c.drawArc(-i,-i,i,i,j,76,false,p);
            }
            if(type!=2){
                if(type==1)c.translate(0,5);
                Path triangle=new Path();triangle.moveTo(-5,-7);triangle.lineTo(7,0);triangle.lineTo(-5,7);triangle.close();
                p.setStyle(Paint.Style.FILL);c.drawPath(triangle,p);
            }
            c.restore();
        }
    }
}
