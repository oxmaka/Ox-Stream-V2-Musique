package fr.ox.v2;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;

/** Pointeur local au lecteur. Il ne reçoit pas les appuis tactiles de l'utilisateur. */
final class RemotePointer extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float xFraction=.5f, yFraction=.5f;
    private int armedKey=KeyEvent.KEYCODE_UNKNOWN;
    private View armedView;
    private final Runnable timeout=()->setVisibility(INVISIBLE);

    RemotePointer(Context context){
        super(context);
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(INVISIBLE);
    }

    private void reveal(int duration){
        removeCallbacks(timeout);
        setVisibility(VISIBLE);
        invalidate();
        postDelayed(timeout,duration);
    }
    void reset(boolean show){
        dismiss();
        xFraction=.5f;yFraction=.5f;
        if(show)reveal(5200);
    }
    void dismiss(){
        cancelPress();removeCallbacks(timeout);setVisibility(INVISIBLE);
    }
    private void cancelPress(){
        armedView=null;armedKey=KeyEvent.KEYCODE_UNKNOWN;
    }
    static boolean selectKey(int code){
        return code==KeyEvent.KEYCODE_DPAD_CENTER||code==KeyEvent.KEYCODE_ENTER||
               code==KeyEvent.KEYCODE_NUMPAD_ENTER||code==KeyEvent.KEYCODE_BUTTON_A||
               code==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||code==KeyEvent.KEYCODE_MEDIA_PLAY;
    }
    static boolean direction(int code){
        return code==KeyEvent.KEYCODE_DPAD_LEFT||code==KeyEvent.KEYCODE_DPAD_RIGHT||
               code==KeyEvent.KEYCODE_DPAD_UP||code==KeyEvent.KEYCODE_DPAD_DOWN;
    }
    private static float bound(float value,int size){
        float margin=Math.min(.5f,2f/Math.max(1,size));
        return Math.max(margin,Math.min(1f-margin,value));
    }
    void scroll(View target,boolean down){
        cancelPress();
        MotionEvent.PointerProperties pp=new MotionEvent.PointerProperties();
        pp.id=0;pp.toolType=MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords pc=new MotionEvent.PointerCoords();
        pc.x=xFraction*target.getWidth();pc.y=yFraction*target.getHeight();
        pc.setAxisValue(MotionEvent.AXIS_VSCROLL,down?-5f:5f);
        long now=SystemClock.uptimeMillis();
        MotionEvent wheel=MotionEvent.obtain(now,now,MotionEvent.ACTION_SCROLL,1,
            new MotionEvent.PointerProperties[]{pp},new MotionEvent.PointerCoords[]{pc},
            0,0,1f,1f,0,0,InputDevice.SOURCE_MOUSE,0);
        try{target.dispatchGenericMotionEvent(wheel);}finally{wheel.recycle();}
        reveal(3000);
    }
    boolean key(KeyEvent event,View target){
        int code=event.getKeyCode(), action=event.getAction();
        if(direction(code)){
            if(action==KeyEvent.ACTION_DOWN){
                cancelPress();
                int w=getWidth(),h=getHeight();
                if(w>0&&h>0){
                    float amount=Math.max(2f,Math.min(w,h)*Math.min(.068f,.012f+event.getRepeatCount()*.0035f));
                    if(code==KeyEvent.KEYCODE_DPAD_LEFT)xFraction=bound(xFraction-amount/w,w);
                    if(code==KeyEvent.KEYCODE_DPAD_RIGHT)xFraction=bound(xFraction+amount/w,w);
                    if(code==KeyEvent.KEYCODE_DPAD_UP)yFraction=bound(yFraction-amount/h,h);
                    if(code==KeyEvent.KEYCODE_DPAD_DOWN)yFraction=bound(yFraction+amount/h,h);
                }
                reveal(3600);
            }
            return true;
        }
        if(!selectKey(code))return false;
        if(action==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0){
            if(code==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||code==KeyEvent.KEYCODE_MEDIA_PLAY){
                xFraction=.5f;yFraction=.5f;
            }
            armedKey=code;armedView=target;reveal(3600);
        }else if(action==KeyEvent.ACTION_UP&&code==armedKey){
            boolean click=target!=null&&target==armedView&&!event.isCanceled();
            cancelPress();
            reveal(750);
            if(click)tap(target);
        }
        return true;
    }
    // Un seul geste court par validation, y compris si OK est maintenu.
    private void tap(View target){
        if(!target.isShown()||getWidth()==0||getHeight()==0)return;
        int[] from=new int[2],to=new int[2];
        getLocationInWindow(from);target.getLocationInWindow(to);
        float x=xFraction*getWidth()+from[0]-to[0],y=yFraction*getHeight()+from[1]-to[1];
        if(x<0||y<0||x>=target.getWidth()||y>=target.getHeight())return;
        MotionEvent.PointerProperties pp=new MotionEvent.PointerProperties();
        pp.id=0;pp.toolType=MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords pc=new MotionEvent.PointerCoords();
        pc.x=x;pc.y=y;pc.size=.03f;pc.pressure=1;
        long start=SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
            if(action==MotionEvent.ACTION_UP)pc.pressure=0;
            MotionEvent touch=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,1,
                new MotionEvent.PointerProperties[]{pp},new MotionEvent.PointerCoords[]{pc},
                0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
            try{target.dispatchTouchEvent(touch);}finally{touch.recycle();}
        }
    }
    @Override protected void onDraw(Canvas c){
        float u=Math.max(1f,Math.min(getWidth(),getHeight())/540f);
        c.translate(getWidth()*xFraction,getHeight()*yFraction);
        paint.setStyle(Paint.Style.STROKE);
        float r=(armedView==null?12:9)*u;
        paint.setColor(0xe0000612);paint.setStrokeWidth(5*u);c.drawCircle(0,0,r,paint);
        paint.setColor(0xff62ffd3);paint.setStrokeWidth(2.5f*u);c.drawCircle(0,0,r,paint);
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xff081020);c.drawCircle(0,0,4*u,paint);
        paint.setColor(Color.WHITE);c.drawCircle(0,0,2.4f*u,paint);
    }
    @Override protected void onDetachedFromWindow(){dismiss();super.onDetachedFromWindow();}
}
