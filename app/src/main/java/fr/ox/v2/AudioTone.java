package fr.ox.v2;

import android.content.*;
import androidx.media3.common.audio.BaseAudioProcessor;
import java.nio.*;
import androidx.media3.common.C;
import androidx.media3.common.audio.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.audio.*;

/** Égaliseur stéréo ou multicanal. Les calculs et les états de filtre restent sur le fil audio. */
final class AudioTone extends BaseAudioProcessor {
    static final int[] HZ={31,63,125,250,500,1000,2000,4000,8000,16000};
    static final String[] NAMES={"Neutre","Graves","Voix","Acoustique","Rock","Électronique","Douce nuit"};
    static final int[][] PRESETS={
        {0,0,0,0,0,0,0,0,0,0},{6,5,4,2,0,0,0,0,0,0},{-3,-2,-1,0,2,3,4,2,0,-1},
        {2,2,1,1,0,1,2,3,2,1},{4,3,2,0,-2,-1,1,3,4,4},{4,4,2,0,-2,0,1,2,3,4},{-5,-3,-1,0,1,1,0,-1,-3,-5}};
    static int[] read(SharedPreferences prefs){
        int[] gains=new int[10];
        for(int i=0;i<10;i++)gains[i]=Math.max(-10,Math.min(10,prefs.getInt("eq"+i,0)));
        return gains;
    }
    static void save(SharedPreferences prefs,int[] gains){
        SharedPreferences.Editor e=prefs.edit();
        for(int i=0;i<10;i++)e.putInt("eq"+i,gains[i]);
        e.apply();
    }
    static DefaultRenderersFactory renderer(Context app,AudioTone eq){
        return new DefaultRenderersFactory(app){
            @Override protected AudioSink buildAudioSink(Context c,boolean floats,boolean params){
                return new DefaultAudioSink.Builder(c).setAudioProcessors(new AudioProcessor[]{eq}).build();
            }
        };
    }
    volatile int[] desired=PRESETS[0];
    private int[] applied;
    private double[] coeff,left,right;
    private int filters;
    private double scale;
    @Override protected AudioFormat onConfigure(AudioFormat in){
        return in.encoding==C.ENCODING_PCM_16BIT&&in.channelCount>0&&in.sampleRate>0?in:AudioFormat.NOT_SET;
    }
    @Override protected void onFlush(){applied=null;}
    private void configure(int[] gains){
        applied=gains;filters=0;int peak=0;
        coeff=new double[50];
        left=new double[10*inputAudioFormat.channelCount];right=new double[left.length];
        for(int i=0;i<10;i++){
            int gain=gains[i];if(gain==0||HZ[i]>=inputAudioFormat.sampleRate*0.49)continue;
            peak=Math.max(peak,gain);
            double a=Math.pow(10,gain/40d),w=2*Math.PI*HZ[i]/inputAudioFormat.sampleRate;
            double alpha=Math.sin(w)/(2*1.41),norm=1/(1+alpha/a);
            int k=5*filters++;
            coeff[k]=(1+alpha*a)*norm;coeff[k+1]=-2*Math.cos(w)*norm;
            coeff[k+2]=(1-alpha*a)*norm;coeff[k+3]=coeff[k+1];coeff[k+4]=(1-alpha/a)*norm;
        }
        scale=Math.pow(10,-peak/20d);
    }
    @Override public void queueInput(ByteBuffer input){
        int[] gains=desired;
        if(applied!=gains)configure(gains);
        int size=input.remaining();
        ByteBuffer output=replaceOutputBuffer(size).order(ByteOrder.nativeOrder());
        if(filters==0){output.put(input);output.flip();return;}
        input.order(ByteOrder.nativeOrder());
        int channels=inputAudioFormat.channelCount,c=0;
        while(input.remaining()>=2){
            double value=input.getShort()*scale;
            for(int i=0;i<filters;i++){
                int cell=c*10+i,k=i*5;
                double y=value*coeff[k]+left[cell];
                left[cell]=value*coeff[k+1]-y*coeff[k+3]+right[cell];
                right[cell]=value*coeff[k+2]-y*coeff[k+4];value=y;
            }
            output.putShort((short)Math.round(Math.max(-32768d,Math.min(32767d,value))));
            if(++c==channels)c=0;
        }
        if(input.hasRemaining())output.put(input.get());
        output.flip();
    }
}
