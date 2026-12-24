import java.io.File;import java.util.*;
public class StartS extends Land{
  static final int FPS=24;static final double ARRIVE=5.6,CAP=6.9,LOOP=8.5,END=11.5;
  static double pulse(double t,double c,double w){return Math.max(0,1-Math.abs(t-c)/w);}
  static double flick(double t,double c){double x=(t-c)/.55;return x<0||x>1?0:Math.sin(Math.PI*x)*(.8+.2*Math.cos(x*25));}
  static double blink(double t,double c){return ss(0,1,1.6*pulse(t,c,.15));}
  static double hop(double t,double c){double x=(t-c)/.45;return x<0||x>1?0:.55*4*x*(1-x);}
  public static void main(String[] a)throws Exception{
    String qos=System.getProperty("qos");if(qos!=null)new ProcessBuilder("powershell","-NoProfile","-ExecutionPolicy","Bypass","-File",qos,"-id",""+ProcessHandle.current().pid()).inheritIO().start().waitFor();
    int W=Integer.parseInt(a[0]),spp=Integer.parseInt(a[1]);String out=a[2];double from=Double.parseDouble(a[3]),to=Double.parseDouble(a[4]),every=Double.parseDouble(a[5]);
    poolC=v(0,0,0);floor=rgb(0xB9CCF7);bgTop=rgb(0xDCE6FF);bgBot=rgb(0xB9CCF7);sky=v(.62,.70,.88);key=norm(v(-.5,1,.75));keyCol=v(1.55,1.45,1.25);fogA=8;fogB=22;if(a.length>6&&a[6].equals("dark")){floor=rgb(0x2C437C);bgTop=rgb(0x111827);bgBot=rgb(0x1C2A4C);sky=v(.30,.37,.58);keyCol=v(1.9,1.72,1.42);poolC=v(0,0,1);poolR=15;poolMin=.15;fogA=6;fogB=17;floorF=.075;floorG=.10;}else{floorF=.05;floorG=.12;}cam=v(0,3.4,17.5);tgt=v(0,2.0,0);fov=34;sy=-.035;
    String word="EduLudo";double[][] c={RED,YELLOW,GREEN,BLUE,RED,YELLOW,GREEN};double x=-7.2;for(int i=0;i<7;i++)x+=letter(word.charAt(i),x,0,0,3.6,.42,.05*(i%2==0?1:-1),0,c[i])+.17;
    List<P> still=new ArrayList<>(prims);
    List<double[]> q=new ArrayList<>();for(double X=-46;X<-8;X+=2.2)q.add(v(X,.45,3.1+.75*Math.sin(X*.62)));
    q.addAll(List.of(v(-6.6,.45,3.0),v(-5.0,.45,2.45),v(-3.6,.45,2.4),v(-2.2,.45,3.1),v(-.4,.45,3.3),v(1.4,.45,2.5),v(3.2,.45,2.2),v(5,.45,2.8),v(6.7,.45,2.3),v(7.6,.45,.6)));
    q.addAll(List.of(v(6.9,.55,-1.3),v(5.2,.9,-1.75),v(3.2,1.5,-1.7),v(1.3,2.2,-1.6),v(.15,3.0,-1.35),v(.15,3.75,-.75),v(.35,4.1,.1),v(.4,4.3,.6)));
    List<double[]> raw=spline(q.toArray(new double[0][]),60);double[] al=new double[raw.size()];double hx=0,tx=0;
    for(int i=1;i<al.length;i++){double[] d=sub(raw.get(i),raw.get(i-1));al[i]=al[i-1]+Math.sqrt(dot(d,d));if(raw.get(i)[0]<-10.6)hx=al[i];if(raw.get(i)[0]<-7.0)tx=al[i];}
    double total=al[al.length-1],LEN=total-tx,travel=total-hx;System.out.printf("length %.1f travel %.1f%n",LEN,travel);
    int n0=(int)Math.round(from*FPS),n1=(int)Math.round(to*FPS),st=(int)Math.max(1,Math.round(every*FPS));long t0=System.nanoTime();
    for(int f=n0;f<n1;f+=st){File file=new File(String.format("%s/f%04d.png",out,f));if(file.exists())continue;double t=f/(double)FPS;prims.clear();prims.addAll(still);
      double e=Math.min(1,t/ARRIVE);double h=hx+travel*(e<.62?e*1.27:1-(1-.7874)*Math.pow((1-e)/.38,1.27*.38/(1-.7874)));
      double idle=ss(ARRIVE-.6,ARRIVE+.8,t),w=2*Math.PI*(t-LOOP)/(END-LOOP),rest=ss(7.4,8.5,t);
      double yaw=-.62*ss(5.5,5.85,t)*(1-ss(6.05,6.4,t))+.62*ss(6.05,6.4,t)*(1-ss(6.5,6.8,t))+.10*rest*Math.sin(w);
      double hit=t>CAP?Math.exp(-(t-CAP)*6)*Math.sin((t-CAP)*15):0;double dip=-.22*hit;
      int N=(int)(LEN/.07);double step=LEN/N;double[][] p=new double[N+1][];int j=0;
      for(int i=0;i<=N;i++){double s=Math.max(0,Math.min(total-1e-6,h-LEN+i*step));while(j<al.length-2&&al[j+1]<s)j++;double k=(s-al[j])/Math.max(1e-9,al[j+1]-al[j]);double[] b=add(raw.get(j),sub(raw.get(j+1),raw.get(j)),k);
        double ground=1-ss(.5,.95,b[1]);double r=rad(i*step,LEN,.45);double nose=1-ss(0,1.9,(N-i)*step);b[1]+=ground*(r-.012-.45+nose*.42);
        double hi=ss(1.6,4.3,b[1]);b[0]+=hi*idle*(.13*Math.sin(w)*rest+.35*yaw);b[1]+=hi*(rest*.05*Math.sin(2*w)+dip);
        b[2]+=ground*.05*Math.sin(i*step*1.3-2*w)*rest;p[i]=b;}
      double[] tan=norm(sub(p[N],p[N-6]));double face=ss(2.0,4.0,p[N][1]);double[] fl=norm(v(tan[0],tan[1]*.35,tan[2]));if(p[N][1]>1.4)fl=norm(add(fl,v(0,0,1),.45*ss(1.4,2.4,p[N][1])));
      double[] cl=norm(v(-.03+Math.sin(yaw),-.02+dip*.6,Math.cos(yaw)));double[] look=norm(mix(fl,cl,face));
      double gl=pulse(t,1.85,.9);if(face==0)look=norm(add(look,v(0,.05,1),.9*ss(0,1,gl)));
      BLINK=Math.max(Math.max(blink(t,2.45),blink(t,6.22)),Math.max(blink(t,7.12),blink(t,10.1)));
      TONG=Math.max(Math.max(flick(t,1.4),flick(t,2.8)),Math.max(flick(t,7.6),flick(t,9.1)));
      double fall=Math.max(0,1-Math.pow(Math.max(0,(t-(CAP-.55))/.55),2));CAPY=t<CAP?4.2*fall:.16*Math.abs(hit);CAPR=t<CAP?.5*fall:.10*hit;
      body(p,N,step,LEN,.45,1.42,look,v(.06*Math.sin(w)*rest,1,0),t>CAP-.55);
      Ideas.baby(-5.2,hop(t,1.0)-.02,4.6,(1.15)*1.12,YELLOW,sub(cam,v(-5.2,1,4.6)),0);Ideas.baby(5.4,hop(t,2.95)-.02,4.7,(1.15)*1.12,RED,sub(cam,v(5.4,1,4.7)),0);Ideas.baby(3.9,hop(t,2.7)-.02,5.2,(1.15)*1.12,BLUE,sub(cam,v(3.9,1,5.2)),0);double dh=hop(t,1.3);die(-3.4,.488+dh,5.0,.5,0,.5+.6*dh,dh*.25);
      for(P z:prims)z.fin();render(W,spp,file);
      if((f-n0)%24==0)System.out.printf("frame %d, %.0f s%n",f,(System.nanoTime()-t0)/1e9);}
    System.out.println("done");}
}
