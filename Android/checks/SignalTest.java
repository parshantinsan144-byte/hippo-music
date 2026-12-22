package in.hippo.player;
import java.nio.*;
import static java.lang.Math.*;

public class SignalTest {
    static double run(int hz,int[] gain,int rate){
        Engine engine=new Engine(rate,2);
        ByteBuffer in=ByteBuffer.allocate(rate*4),out=ByteBuffer.allocate(rate*4);
        for(int i=0;i<rate;i++)in.putShort((short)(10000*sin(i*2*PI*hz/rate))).putShort((short)0);
        in.flip();engine.process(in,out,gain);out.flip();
        double energy=0;
        for(int i=0;i<rate;i++){
            short x=out.getShort();
            if(out.getShort()!=0)throw new AssertionError("channel bleed");
            if(i>=rate/2)energy+=x*x;
        }
        float[] f=new float[10];engine.read(f);
        if(hz==1000&&f[5]<f[1])throw new AssertionError("spectrum");
        return sqrt(energy);
    }
    public static void main(String[] args){
        for(int rate:new int[]{44100,48000}){
            for(int i=0;i<10;i++){
                int hz=Engine.HZ[i];int[] a=new int[11];
                double flat=run(hz,a,rate);a[i]=-9;
                double db=20*log10(run(hz,a,rate)/flat);
                if(abs(db+9)>.15)throw new AssertionError(hz+" "+db);
                a[i]=9;
                if(abs(20*log10(run(hz,a,rate)/flat))>.15)throw new AssertionError("gain");
            }
            int[] bass=new int[11];bass[10]=9;
            if(run(31,bass,rate)<2*run(4000,bass,rate))throw new AssertionError("bass boost");
            System.out.println(rate+" Hz passed all bands, bass boost, FFT and stereo isolation");
        }
    }
}
