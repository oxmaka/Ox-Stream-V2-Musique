package fr.ox.v2;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;

import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.lang.ref.WeakReference;

abstract class OxPage extends Activity {
    static final int PAPER=0xfff5f8ff, MINT=0xff5cf6c2, MUTED=0xffaebcd1, INK=0xff090e18;
    SharedPreferences prefs;
    LinearLayout page;
    ScrollView scroll;
    int accent,scale;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    abstract void render(int focus);
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("ox_v2_window",MODE_PRIVATE);
        if(Hub.session==null){
            Hub.session=new Hub.Session(prefs);
            getApplication().registerActivityLifecycleCallbacks(Hub.session);
        }
        getWindow().setStatusBarColor(INK);
        getWindow().setNavigationBarColor(INK);
        scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(INK);
        scroll.setFitsSystemWindows(true);
        page=new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        setContentView(scroll);
        updateStyle();
    }
    void updateStyle(){
        accent=new int[]{MINT,0xff8ad9ff,0xffffb894,0xffcbb5ff}[prefs.getInt("accent",0)];
        scale=prefs.getInt("text",0)*2;
        int pad=Math.max(18,(Math.round(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density)-680)/2);
        page.setPadding(dp(pad),dp(22),dp(pad),dp(42));
    }
    GradientDrawable shape(int color,int border){
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);g.setCornerRadius(dp(15));
        if(border!=0)g.setStroke(dp(2),border);
        return g;
    }
    TextView label(String value,int sp,int color,boolean bold){
        TextView t=new TextView(this);
        t.setText(value);t.setTextColor(color);t.setTextSize(sp+scale);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    void add(View v,int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(top);page.addView(v,lp);
    }
    LinearLayout row(String left,String right,boolean primary,View.OnClickListener action){
        LinearLayout r=new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(18),dp(13),dp(18),dp(13));r.setMinimumHeight(dp(56));
        r.addView(label(left,16,primary?INK:PAPER,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView t=label(right,15,primary?INK:accent,false);
        t.setMaxWidth(dp(156));t.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        r.addView(t);
        StateListDrawable g=new StateListDrawable();
        g.addState(new int[]{android.R.attr.state_pressed},shape(0xff91b7ba,PAPER));
        g.addState(new int[]{android.R.attr.state_focused},shape(primary?accent:0xff25354b,PAPER));
        g.addState(new int[]{},shape(primary?accent:0xff171f2f,0));
        r.setBackground(g);r.setOnClickListener(action);r.setFocusable(true);
        add(r,8);return r;
    }
    void heading(String s){
        TextView h=label(s,13,accent,true);h.setLetterSpacing(.12f);add(h,24);
    }
}
