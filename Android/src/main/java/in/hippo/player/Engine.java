package in.hippo.player;
import java.nio.ByteBuffer;
import java.util.Arrays;
import static java.lang.Math.*;

// Pure Java PCM signal path. Only the audio thread owns the filter histories.
final class Engine {
    static final int[] HZ={31,63,125,250,500,1000,2000,4000,8000,16000};
    static final int N=2048;
    private final int rate,channels;
    private final double[][] coeff=new double[10][5];
    private final double[] z1,z2;
    private final double[] real=new double[N],imag=new double[N],window=new double[N];
    private final double[] sine=new double[N/2],cosine=new double[N/2];
    private final float[] levels=new float[10];
    private int cursor;
    private double preamp=1;
    private int[] last;

    Engine(int hz,int count){
        rate=hz;channels=count;
        z1=new double[10*count];z2=new double[10*count];
        for(int i=0;i<N;i++)window[i]=.5-.5*cos(2*PI*i/(N-1));
        for(int i=0;i<N/2;i++){
            sine[i]=sin(-2*PI*i/N);cosine[i]=cos(-2*PI*i/N);
        }
    }

    // Peaking biquads, one octave spacing. Bass adds a tapered boost to the first three.
    private void configure(int[] gain){
        int headroom=0;
        for(int i=0;i<10;i++){
            int db=gain[i]+(i<3?gain[10]*(3-i)/3:0);
            if(HZ[i]>=rate*.49)db=0;
            headroom=max(headroom,db);
            double w=2*PI*min(HZ[i],rate*.48)/rate;
            double a=pow(10,db/40.),alpha=sin(w)/(2*1.41),norm=1/(1+alpha/a);
            double[] c=coeff[i];
            c[0]=(1+alpha*a)*norm;c[1]=-2*cos(w)*norm;c[2]=(1-alpha*a)*norm;
            c[3]=c[1];c[4]=(1-alpha/a)*norm;
        }
        preamp=pow(10,-headroom/20.);
        last=gain;
    }

    void process(ByteBuffer in,ByteBuffer out,int[] gain){
        if(last!=gain)configure(gain);
        while(in.remaining()>=2*channels){
            double mono=0;
            for(int ch=0;ch<channels;ch++){
                double x=in.getShort()*preamp;
                for(int b=0;b<10;b++){
                    double[] c=coeff[b];
                    int k=ch*10+b;
                    double y=x*c[0]+z1[k];
                    z1[k]=x*c[1]-y*c[3]+z2[k];
                    z2[k]=x*c[2]-y*c[4];
                    x=y;
                }
                short sample=(short)max(-32768,min(32767,round(x)));
                out.putShort(sample);
                mono+=sample;
            }
            real[cursor]=mono/(channels*32768.)*window[cursor];
            if(++cursor==N){analyse();cursor=0;}
        }
    }

    synchronized void read(float[] target){System.arraycopy(levels,0,target,0,10);}

    private void analyse(){
        Arrays.fill(imag,0);
        for(int i=1,j=0;i<N;i++){
            int bit=N>>1;
            for(;(j&bit)!=0;bit>>=1)j^=bit;
            j^=bit;
            if(i<j){double v=real[i];real[i]=real[j];real[j]=v;}
        }
        for(int len=2;len<=N;len*=2){
            for(int i=0;i<N;i+=len){
                for(int k=0;k<len/2;k++){
                    int a=i+k,b=a+len/2,p=k*N/len;
                    double x=real[b]*cosine[p]-imag[b]*sine[p];
                    double y=real[b]*sine[p]+imag[b]*cosine[p];
                    real[b]=real[a]-x;imag[b]=imag[a]-y;
                    real[a]+=x;imag[a]+=y;
                }
            }
        }
        synchronized(this){
            for(int i=0;i<10;i++){
                double peak=0;
                int low=max(1,(int)ceil(HZ[i]*.707*N/rate));
                int high=min(N/2,max(low,(int)(HZ[i]*1.414*N/rate)));
                for(int k=low;k<=high;k++)peak=max(peak,real[k]*real[k]+imag[k]*imag[k]);
                levels[i]=(float)min(1,log1p(sqrt(peak)*180/N)/3.5);
            }
        }
    }
}
