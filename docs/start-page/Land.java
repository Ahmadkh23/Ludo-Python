import java.awt.*; import java.awt.font.*; import java.awt.geom.*; import java.awt.image.BufferedImage;
import java.io.File; import java.util.*; import java.util.List; import java.util.stream.IntStream;
/** Small path tracer for the EduLudo start page pictures: python, board, pawns, dice, letters. */
public class Land {
  // ---------- vectors
  static double[] v(double x,double y,double z){return new double[]{x,y,z};}
  static double[] sub(double[] a,double[] b){return v(a[0]-b[0],a[1]-b[1],a[2]-b[2]);}
  static double[] add(double[] a,double[] b,double t){return v(a[0]+b[0]*t,a[1]+b[1]*t,a[2]+b[2]*t);}
  static double dot(double[] a,double[] b){return a[0]*b[0]+a[1]*b[1]+a[2]*b[2];}
  static double[] cross(double[] a,double[] b){return v(a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]);}
  static double[] norm(double[] a){double l=Math.sqrt(dot(a,a));return v(a[0]/l,a[1]/l,a[2]/l);}
  static double[] rgb(int h){double[] c=new double[3];for(int i=0;i<3;i++){double s=((h>>(16-8*i))&255)/255.;c[i]=s<=.04045?s/12.92:Math.pow((s+.055)/1.055,2.4);}return c;}
  static double[] mix(double[] a,double[] b,double t){t=Math.max(0,Math.min(1,t));return v(a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t,a[2]+(b[2]-a[2])*t);}
  static double ss(double a,double b,double x){x=Math.max(0,Math.min(1,(x-a)/(b-a)));return x*x*(3-2*x);}
  static double smin(double a,double b,double k){double h=Math.max(k-Math.abs(a-b),0)/k;return Math.min(a,b)-h*h*k/4;}
  static double box(double x,double y,double z,double a,double b,double c,double r){double qx=Math.abs(x)-a+r,qy=Math.abs(y)-b+r,qz=Math.abs(z)-c+r;
    return Math.sqrt(sq(Math.max(qx,0))+sq(Math.max(qy,0))+sq(Math.max(qz,0)))+Math.min(Math.max(qx,Math.max(qy,qz)),0)-r;}
  static double sq(double a){return a*a;}
  static double ell(double x,double y,double z,double a,double b,double c){double k0=Math.sqrt(sq(x/a)+sq(y/b)+sq(z/c)),k1=Math.sqrt(sq(x/a/a)+sq(y/b/b)+sq(z/c/c));return k1<1e-9?-Math.min(a,Math.min(b,c)):k0*(k0-1)/k1;}
  static double cap(double x,double y,double z,double[] a,double[] b,double r1,double r2){double bx=b[0]-a[0],by=b[1]-a[1],bz=b[2]-a[2];
    double h=((x-a[0])*bx+(y-a[1])*by+(z-a[2])*bz)/(bx*bx+by*by+bz*bz);h=Math.max(0,Math.min(1,h));
    return Math.sqrt(sq(x-a[0]-bx*h)+sq(y-a[1]-by*h)+sq(z-a[2]-bz*h))-(r1+(r2-r1)*h);}
  // ---------- shapes: a distance function in local space inside a box
  static abstract class P{double[] o={0,0,0},X={1,0,0},Y={0,1,0},Z={0,0,1},lo,hi,L,H;double gloss=.2;
    abstract double d(double x,double y,double z);abstract double[] c(double x,double y,double z,double[] n);
    P at(double x,double y,double z){o=v(x,y,z);return this;}
    P rot(double ax,double ay,double az){X=R(v(1,0,0),ax,ay,az);Y=R(v(0,1,0),ax,ay,az);Z=R(v(0,0,1),ax,ay,az);return this;}
    P frame(double[] f,double[] up){Z=norm(f);X=norm(cross(up,Z));Y=cross(Z,X);return this;}
    P bound(double a,double b,double c,double d,double e,double f){L=v(a,b,c);H=v(d,e,f);return this;}
    void fin(){lo=v(1e9,1e9,1e9);hi=v(-1e9,-1e9,-1e9);for(int i=0;i<8;i++){double a=(i&1)==0?L[0]:H[0],b=(i&2)==0?L[1]:H[1],c=(i&4)==0?L[2]:H[2];
      for(int k=0;k<3;k++){double q=o[k]+X[k]*a+Y[k]*b+Z[k]*c;lo[k]=Math.min(lo[k],q);hi[k]=Math.max(hi[k],q);}}}
    double w(double px,double py,double pz){px-=o[0];py-=o[1];pz-=o[2];return d(px*X[0]+py*X[1]+pz*X[2],px*Y[0]+py*Y[1]+pz*Y[2],px*Z[0]+py*Z[1]+pz*Z[2]);}
    double[] loc(double[] p){double[] q=sub(p,o);return v(dot(q,X),dot(q,Y),dot(q,Z));}
  }
  static double[] R(double[] a,double x,double y,double z){double c=Math.cos(x),s=Math.sin(x);a=v(a[0],c*a[1]-s*a[2],s*a[1]+c*a[2]);c=Math.cos(z);s=Math.sin(z);a=v(c*a[0]-s*a[1],s*a[0]+c*a[1],a[2]);c=Math.cos(y);s=Math.sin(y);return v(c*a[0]+s*a[2],a[1],-s*a[0]+c*a[2]);}
  static final List<P> prims=new ArrayList<>(); static P put(P p){prims.add(p);return p;}
  // ---------- BVH
  static double[][] nb; static int[] nl,nr; static P[] ps; static int nn;
  static int build(int a,int b){int id=nn++;double[] m={1e9,1e9,1e9,-1e9,-1e9,-1e9};for(int i=a;i<b;i++)for(int k=0;k<3;k++){m[k]=Math.min(m[k],ps[i].lo[k]);m[3+k]=Math.max(m[3+k],ps[i].hi[k]);}
    nb[id]=m;if(b-a<=1){nl[id]=-1-a;return id;}int ax=0;for(int k=1;k<3;k++)if(m[3+k]-m[k]>m[3+ax]-m[ax])ax=k;final int f=ax;Arrays.sort(ps,a,b,Comparator.comparingDouble(p->p.lo[f]+p.hi[f]));int c=(a+b)/2;int l=build(a,c),r=build(c,b);nl[id]=l;nr[id]=r;return id;}
  static class Hit{double t;P p;int[] st=new int[64];}
  static final double EPS=3e-4;
  static double slab(double[] m,double[] o,double[] iv,double tm){double a=0,b=tm;for(int k=0;k<3;k++){double t1=(m[k]-o[k])*iv[k],t2=(m[3+k]-o[k])*iv[k];a=Math.max(a,Math.min(t1,t2));b=Math.min(b,Math.max(t1,t2));}return a<=b?a:-1;}
  static void trace(double[] o,double[] d,double tm,Hit h,boolean any){h.t=tm;h.p=null;double[] iv={1/d[0],1/d[1],1/d[2]};
    int sp=0;h.st[sp++]=0;while(sp>0){int n=h.st[--sp];double a=slab(nb[n],o,iv,h.t);if(a<0)continue;
      if(nl[n]>=0){h.st[sp++]=nl[n];h.st[sp++]=nr[n];continue;}
      P p=ps[-1-nl[n]];double end=h.t;for(int k=0;k<3;k++)end=Math.min(end,Math.max((nb[n][k]-o[k])*iv[k],(nb[n][3+k]-o[k])*iv[k]));
      double t=a;for(int i=0;i<90&&t<end;i++){double q=p.w(o[0]+d[0]*t,o[1]+d[1]*t,o[2]+d[2]*t);if(q<EPS){h.t=t;h.p=p;break;}t+=q*.93;}
      if(any&&h.p!=null)return;}
    if(d[1]<0){double t=-o[1]/d[1];if(t>1e-4&&t<h.t){h.t=t;h.p=FLOOR;}}}
  static final P FLOOR=new P(){double d(double x,double y,double z){return y;}double[] c(double x,double y,double z,double[] n){return floor;}};
  static double[] floor,bgTop,bgBot,key,keyCol,sky,poolC;static double poolR=99,poolMin=1,fogA=14,fogB=30;
  static double[] env(double[] d,boolean spec){double t=ss(-.1,.9,d[1]);double[] c=mix(v(sky[0]*.55,sky[1]*.55,sky[2]*.6),sky,t);
    if(spec){double[] a=norm(v(-.75,.8,.55));double k=dot(d,a);if(k>.9)c=add(c,keyCol,1.1*ss(.9,.93,k));double[] b=norm(v(.9,.35,.3));k=dot(d,b);if(k>.93)c=add(c,v(.8,.95,1.3),1.2*ss(.93,.96,k));}return c;}
  static double[] normal(P p,double[] q){if(p==FLOOR)return v(0,1,0);double e=6e-4;return norm(v(p.w(q[0]+e,q[1],q[2])-p.w(q[0]-e,q[1],q[2]),p.w(q[0],q[1]+e,q[2])-p.w(q[0],q[1]-e,q[2]),p.w(q[0],q[1],q[2]+e)-p.w(q[0],q[1],q[2]-e)));}
  static double[] cosDir(double[] n,SplittableRandom r,double rough){double a=2*Math.PI*r.nextDouble(),z=2*r.nextDouble()-1,s=Math.sqrt(1-z*z);double[] d=v(n[0]+rough*s*Math.cos(a),n[1]+rough*s*Math.sin(a),n[2]+rough*z);double l=dot(d,d);return l<1e-8?n:norm(d);}
  static double[] radiance(double[] o,double[] d,SplittableRandom r,Hit h,double[] bg,double[] aux){double[] L={0,0,0},T={1,1,1};boolean spec=true;double fog=0;
    for(int b=0;b<5;b++){trace(o,d,200,h,false);
      if(h.p==null){double[] e=b==0?bg:env(d,spec);for(int k=0;k<3;k++)L[k]+=T[k]*e[k];break;}
      P p=h.p;double[] q=add(o,d,h.t);double[] n=normal(p,q);double[] l=p==FLOOR?q:p.loc(q);double[] ln=p==FLOOR?n:v(dot(n,p.X),dot(n,p.Y),dot(n,p.Z));double[] c=p.c(l[0],l[1],l[2],ln);
      if(b==0){if(p!=FLOOR)aux[6]+=1;aux[0]+=c[0];aux[1]+=c[1];aux[2]+=c[2];aux[3]+=n[0];aux[4]+=n[1];aux[5]+=n[2];
        if(p==FLOOR){fog=ss(fogA,fogB,Math.hypot(q[0]-poolC[0],q[2]-poolC[2]));if(r.nextDouble()<fog){for(int k=0;k<3;k++)L[k]+=bg[k];break;}}}
      double cs=Math.max(0,-dot(n,d));double g=p==FLOOR?floorG:p.gloss;double F=p==FLOOR?floorF+.4*Math.pow(1-cs,5):.04+.7*Math.pow(1-cs,5);if(b>1)F=0;
      double[] s=add(q,n,.004);
      if(r.nextDouble()<F){double[] m=add(d,n,-2*dot(d,n));d=cosDir(norm(m),r,g);if(dot(d,n)<=0)break;o=s;spec=true;continue;}
      for(int k=0;k<3;k++)T[k]*=c[k];
      double[] kd=norm(cosDir(key,r,.16));double nl2=dot(n,kd);if(nl2>0){Hit h2=h;trace(s,kd,60,h2,true);if(h2.p==null){double pool=poolMin+(1-poolMin)*(1-ss(poolR*.35,poolR,Math.hypot(q[0]-poolC[0],q[2]-poolC[2])));for(int k=0;k<3;k++)L[k]+=T[k]*keyCol[k]*nl2*pool;}}
      d=cosDir(n,r,1);o=s;spec=false;
      if(b>=2){double m=Math.max(T[0],Math.max(T[1],T[2]));if(r.nextDouble()>m)break;for(int k=0;k<3;k++)T[k]/=m;}}
    for(int k=0;k<3;k++)L[k]=Math.min(L[k],6);return L;}
  // ---------- colours
  static final double[] RED=rgb(0xE8505F),GREEN=rgb(0x35B37E),YELLOW=rgb(0xF6BE3B),BLUE=rgb(0x4377F0),WHITE=rgb(0xF4F6FC),NAVY=rgb(0x22345C),GOLD=rgb(0xFFC94D),INK=rgb(0x131B30),SNAKE=rgb(0x63C552),SPOT=rgb(0x1F8A58),BELLY=rgb(0xF6E7A4),PINK=rgb(0xFF6F8E);
  // ---------- models
  static List<double[]> spline(double[][] c,int per){List<double[]> r=new ArrayList<>();int n=c.length;for(int i=0;i<n-1;i++)for(int j=0;j<per;j++){double t=j/(double)per;double[] a=c[Math.max(0,i-1)],b=c[i],e=c[i+1],f=c[Math.min(n-1,i+2)];double[] q=new double[3];
    for(int k=0;k<3;k++)q[k]=.5*(2*b[k]+(e[k]-a[k])*t+(2*a[k]-5*b[k]+4*e[k]-f[k])*t*t+(3*b[k]-a[k]-3*e[k]+f[k])*t*t*t);r.add(q);}r.add(c[n-1]);return r;}
  /** Even points along the path; the up vector follows the bends, so the pattern stays on the back. */
  static void snake(double[][] ctrl,double R0,double headScale,double[] look,double[] up,boolean capOn){
    List<double[]> raw=spline(ctrl,60);double len=0;for(int i=1;i<raw.size();i++)len+=Math.sqrt(dot(sub(raw.get(i),raw.get(i-1)),sub(raw.get(i),raw.get(i-1))));
    int N=(int)(len/.07);double[][] p=new double[N+1][];p[0]=raw.get(0);int j=0;double acc=0,step=len/N;int m=1;
    for(int i=1;i<raw.size()&&m<N;i++){double[] a=raw.get(i-1),b=raw.get(i);double l=Math.sqrt(dot(sub(b,a),sub(b,a)));while(m<N&&acc+l>=m*step){p[m]=add(a,sub(b,a),(m*step-acc)/l);m++;}acc+=l;}
    while(m<=N){p[m]=raw.get(raw.size()-1);m++;}
    body(p,N,step,len,R0,headScale,look,up,capOn);}
  static double BLINK=0,TONG=1,CAPY=0,CAPR=0;
  static void body(double[][] p,int N,double step,double len,double R0,double headScale,double[] look,double[] up,boolean capOn){
    double[][] U=new double[N+1][];
    double[] u=v(0,1,0);for(int i=0;i<=N;i++){double[] t=norm(sub(p[Math.min(N,i+1)],p[Math.max(0,i-1)]));double[] want=Math.abs(t[1])<.75?v(0,1,0):u;u=norm(add(u,want,.12));u=norm(add(u,t,-dot(u,t)));U[i]=u;}
    final double LEN=len;
    for(int i=0;i<N;i++){final double[] a=p[i],b=p[i+1],ab=sub(b,a),ua=U[i];final double s0=i*step,L2=dot(ab,ab);if(L2<1e-9)continue;final double r1=rad(s0,LEN,R0),r2=rad(s0+step,LEN,R0);final double[] side=norm(cross(ua,norm(ab)));final double stp=step;final double[] ta=norm(sub(p[i+1],p[Math.max(0,i-1)])),tb=norm(sub(p[Math.min(N,i+2)],p[i])),ub=U[i+1];
      P q=new P(){double d(double x,double y,double z){return cap(x,y,z,a,b,r1,r2);}
        double[] c(double x,double y,double z,double[] n){double da=(x-a[0])*ta[0]+(y-a[1])*ta[1]+(z-a[2])*ta[2],db=(b[0]-x)*tb[0]+(b[1]-y)*tb[1]+(b[2]-z)*tb[2];double h=da+db>1e-6?da/(da+db):.5;h=Math.max(-.6,Math.min(1.6,h));double s=s0+h*stp;double[] uu=norm(mix(ua,ub,h)),ax=norm(ab),q0={x-a[0]-ab[0]*h,y-a[1]-ab[1]*h,z-a[2]-ab[2]*h};double cu=dot(q0,uu),sd=dot(q0,cross(uu,ax));double an=Math.atan2(sd,cu);
          double[] col=SNAKE;double pr=1.25*R0/.42;double w=(s/pr)-Math.floor(s/pr)-.5;
          double dia=Math.abs(w)*2.1+Math.abs(an)/1.05;col=mix(mix(SPOT,rgb(0x14603F),.0),col,ss(.80,.88,dia));if(dia<.42)col=mix(GOLD,col,ss(.34,.42,dia));
          double w2=w+.5;w2=w2-Math.round(w2);double dot2=Math.hypot(w2*pr/R0,(Math.abs(an)-1.35)*1.0);col=mix(SPOT,col,ss(.24,.32,dot2));
          col=mix(col,BELLY,ss(1.95,2.12,Math.abs(an)));
          // fine scales
          double q1=s/R0*7+an*3.2,q2=s/R0*7-an*3.2;double g=Math.max(Math.abs(q1/Math.PI-Math.rint(q1/Math.PI)),Math.abs(q2/Math.PI-Math.rint(q2/Math.PI)));
          return mix(col,mix(col,INK,.25),ss(.43,.5,g)*.55);}};
      double r=Math.max(r1,r2)+.002;q.bound(Math.min(a[0],b[0])-r,Math.min(a[1],b[1])-r,Math.min(a[2],b[2])-r,Math.max(a[0],b[0])+r,Math.max(a[1],b[1])+r,Math.max(a[2],b[2])+r);q.gloss=.22;put(q);}
    head(p[N],look,up,headScale,capOn);}
  static double rad(double s,double L,double R){double t=ss(0,Math.min(5.5,L*.4),s);double k=.10+.90*Math.pow(t,.8);double nk=1-.14*ss(L-2.2,L-.7,s);return R*k*nk;}
  static void head(double[] at,double[] look,double[] up,double S,boolean capOn){
    P h=new P(){double d(double x,double y,double z){x/=S;y/=S;z/=S;double a=ell(x,y-.02,z+.05,.62,.50,.68);a=smin(a,ell(x,y+.12,z-.62,.43,.29,.52),.34);a=smin(a,ell(Math.abs(x)-.36,y-.20,z-.24,.20,.20,.24),.14);return a*S*.9;}
      double[] c(double x,double y,double z,double[] n){x/=S;y/=S;z/=S;double[] col=SNAKE;double ax=Math.abs(x);
        double my=-.225+.62*x*x-.10*ss(.55,1.0,z)*0;double cr=y-my; if(z>.1)col=mix(BELLY,col,ss(-.012,.012,cr));else col=mix(BELLY,col,ss(-.30,-.2,y));
        if(z>.2&&ax<.47)col=mix(INK,col,ss(.013,.022,Math.abs(cr)));
        double ch=Math.hypot((ax-.44)/1.0,(y+.045)/.72);if(z>.1)col=mix(mix(PINK,SNAKE,.25),col,ss(.085,.12,ch));
        if(z>.6)col=mix(rgb(0x1B6B3C),col,ss(.022,.035,Math.hypot(ax-.11,(y-.01)*1.3)));
        double dm=ax/.24+Math.abs(z+.25)/.42;if(y>.2)col=mix(SPOT,col,ss(.9,1,dm));return col;}};
    double e=1.1*S;h.o=at;h.frame(look,up).bound(-e,-e,-e,e,e,1.3*S);h.gloss=.18;put(h);
    for(int sgn=-1;sgn<=1;sgn+=2){final int sg=sgn;P y=new P(){double d(double x,double yy,double z){return Math.sqrt(x*x+yy*yy+z*z)-.225*S;}
        double[] c(double x,double yy,double z,double[] n){double a=Math.hypot(n[0]+sg*.2,n[1]-.02);if(n[2]<0)return WHITE;double hl=Math.hypot(n[0]+.14+sg*.2,n[1]-.22);double h2=Math.hypot(n[0]-.14+sg*.2,n[1]+.2);
          double[] col=mix(rgb(0x3A2410),WHITE,ss(.60,.64,a));col=mix(rgb(0x0B0F1C),col,ss(.48,.53,a));col=mix(v(1.6,1.6,1.6),col,Math.min(ss(.14,.17,hl),ss(.06,.085,h2)));double lid=1-2.05*BLINK;if(BLINK>0&&n[1]>lid)col=n[1]<lid+.09?INK:SNAKE;return col;}};
      double b=.27*S;y.X=h.X;y.Y=h.Y;y.Z=h.Z;y.o=wpt(h,sg*.335*S,.235*S,.375*S);y.bound(-b,-b,-b,b,b,b);y.gloss=.04;put(y);}
    // tongue
    if(TONG>.04){double q=.92,g=TONG;tube(h,S,new double[][]{{0,-.225,q},{0,-.225-.065*g,q+.33*g},{0,-.27,q+.5*g}},.045,PINK);tube(h,S,new double[][]{{0,-.27,q+.5*g},{-.12*g,-.27+.07*g,q+.66*g}},.034,PINK);tube(h,S,new double[][]{{0,-.27,q+.5*g},{.12*g,-.27+.07*g,q+.66*g}},.034,PINK);}
    if(capOn){P c=new P(){double d(double x,double y,double z){x/=S;y/=S;z/=S;double a=box(x,y-.24,z,.74,.045,.74,.03);double r=Math.hypot(x,z);double b=Math.max(r-.47+.0*y,Math.abs(y-.05)-.19)-.02;return Math.min(a,b)*S*.9;}
        double[] c(double x,double y,double z,double[] n){return Math.hypot(x,z)<.52*S&&y<-.02*S&&y>-.1*S?GOLD:rgb(0x3458B8);}};
      c.X=norm(add(h.X,h.Y,.13+CAPR));c.Z=norm(add(h.Z,h.Y,-.06));c.Y=cross(c.Z,c.X);c.X=cross(c.Y,c.Z);double[] ang=add(c.X,v(0,0,0),0);
      c.o=wpt(h,0.02*S,.57*S+CAPY,-.12*S);double q=.8*S;c.bound(-q,-.2*S,-q,q,.35*S,q);c.gloss=.35;put(c);
      tube(c,S,new double[][]{{0,.3,0},{0,.31,.02}},.055,GOLD);tube(c,S,new double[][]{{0,.31,0},{.4,.305,.35},{.72,.3,.62},{.78,.22,.68},{.79,-.12,.69}},.022,GOLD);tube(c,S,new double[][]{{.79,-.12,.69},{.79,-.36,.69}},.06,GOLD);}
  }
  static double[] wpt(P h,double x,double y,double z){return add(add(add(h.o,h.X,x),h.Y,y),h.Z,z);}
  static void tube(P h,double S,double[][] t,double r,double[] col){for(int i=0;i+1<t.length;i++){double[] a=wpt(h,t[i][0]*S,t[i][1]*S,t[i][2]*S),b=wpt(h,t[i+1][0]*S,t[i+1][1]*S,t[i+1][2]*S);capsule(a,b,r*S,r*S,col);}}
  static P capsule(double[] a,double[] b,double r1,double r2,double[] col){P q=new P(){double d(double x,double y,double z){return cap(x,y,z,a,b,r1,r2);}double[] c(double x,double y,double z,double[] n){return col;}};double r=Math.max(r1,r2);
    q.bound(Math.min(a[0],b[0])-r,Math.min(a[1],b[1])-r,Math.min(a[2],b[2])-r,Math.max(a[0],b[0])+r,Math.max(a[1],b[1])+r,Math.max(a[2],b[2])+r);return put(q);}
  static void pawn(double x,double y,double z,double s,double[] col){P p=new P(){double d(double X,double Y,double Z){X/=s;Y/=s;Z/=s;double r=Math.hypot(X,Z);double body=0;
        double base=Math.hypot(Math.max(r-.30,0),Math.max(Math.abs(Y-.08)-.03,0))-.05;double t=Math.max(0,Math.min(1,(Y-.1)/.62));double rr=.27-.17*Math.pow(t,.7);double cone=Math.max(r-rr,Math.max(.1-Y,Y-.74))*.8;double col2=Math.hypot(Math.max(r-.13,0),Y-.72)-.045;double hd=Math.sqrt(r*r+sq(Y-.96))-.235;
        return Math.min(smin(smin(base,cone,.1),col2,.05),hd)*s*.9;}double[] c(double X,double Y,double Z,double[] n){return col;}};p.at(x,y,z).bound(-.36*s,0,-.36*s,.36*s,1.2*s,.36*s);p.gloss=.12;put(p);}
  static void die(double x,double y,double z,double s,double ax,double ay,double az){P p=new P(){double d(double X,double Y,double Z){double b=box(X,Y,Z,s,s,s,.24*s);double sp=Math.sqrt(X*X+Y*Y+Z*Z)-1.48*s;return Math.max(b,sp);}
      double[] c(double X,double Y,double Z,double[] n){X/=s;Y/=s;Z/=s;double a=Math.abs(n[0]),b=Math.abs(n[1]),e=Math.abs(n[2]);double u,w;int k;if(a>b&&a>e){u=Y;w=Z;k=n[0]>0?2:5;}else if(b>e){u=X;w=Z;k=n[1]>0?6:1;}else{u=X;w=Y;k=n[2]>0?3:4;}
        double m=9;double g=.46;if(k%2==1)m=Math.min(m,Math.hypot(u,w));if(k>1){m=Math.min(m,Math.hypot(u-g,w-g));m=Math.min(m,Math.hypot(u+g,w+g));}if(k>3){m=Math.min(m,Math.hypot(u-g,w+g));m=Math.min(m,Math.hypot(u+g,w-g));}if(k==6){m=Math.min(m,Math.hypot(u,w-g));m=Math.min(m,Math.hypot(u,w+g));}
        return mix(k==1?RED:NAVY,WHITE,ss(.15,.18,m));}};p.at(x,y,z).rot(ax,ay,az).bound(-s,-s,-s,s,s,s);p.gloss=.1;put(p);}
  static double rr(double x,double y,double a,double r){double qx=Math.abs(x)-a+r,qy=Math.abs(y)-a+r;return Math.hypot(Math.max(qx,0),Math.max(qy,0))+Math.min(Math.max(qx,qy),0)-r;}
  static final Path2D STAR=new Path2D.Double();static{for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5,r=i%2==0?.36:.16;if(i==0)STAR.moveTo(r*Math.cos(a),r*Math.sin(a));else STAR.lineTo(r*Math.cos(a),r*Math.sin(a));}STAR.closePath();}
  static double[] boardCol(double u,double w){ // cells 0..15, w grows towards the viewer
    if(u<0||w<0||u>15||w>15)return NAVY;double[][] cs={RED,GREEN,YELLOW,BLUE};boolean l=u<6,r=u>9,t=w<6,b=w>9;
    if((l||r)&&(t||b)){double cx=l?3:12,cy=t?3:12;double[] col=cs[(r?1:0)+(b?2:0)];double x=u-cx,y=w-cy;double e=rr(x,y,2.86,.55);if(e>0)return NAVY;if(rr(x,y,1.95,.5)>0)return col;double q=Math.hypot(Math.abs(x)-.9,Math.abs(y)-.9);return q<.52?col:WHITE;}
    if(!l&&!r&&!t&&!b){double x=u-7.5,y=w-7.5;if(Math.abs(Math.abs(x)-Math.abs(y))<.05)return WHITE;return Math.abs(x)>Math.abs(y)?(x<0?YELLOW:GREEN):(y<0?RED:BLUE);}
    int i=(int)u,j=(int)w;double x=u-i-.5,y=w-j-.5;if(rr(x,y,.455,.12)>0)return rgb(0x8FA3CC);double[] c=WHITE;
    if(i==7&&j>0&&j<6)c=RED;if(i==7&&j>8&&j<14)c=BLUE;if(j==7&&i>0&&i<6)c=YELLOW;if(j==7&&i>8&&i<14)c=GREEN;
    if(i==1&&j==6||false)c=RED;if(i==8&&j==1)c=GREEN;if(i==13&&j==8)c=BLUE;if(i==6&&j==13)c=YELLOW;
    if((i==6&&j==2)||(i==12&&j==6)||(i==8&&j==12)||(i==2&&j==8))if(STAR.contains(x,y))c=GOLD;return c;}
  static void board(double x,double y,double z,double half,double ax,double ay,double az){P p=new P(){double d(double X,double Y,double Z){return box(X,Y,Z,half,.2,half,.12);}double[] c(double X,double Y,double Z,double[] n){if(n[1]<.7)return rgb(0x2E4680);double k=15/(2*half*.945);return boardCol(X*k+7.5,Z*k+7.5);}};
    p.at(x,y,z).rot(ax,ay,az).bound(-half,-.2,-half,half,.2,half);p.gloss=.14;put(p);}
  static double letter(char ch,double x,double y,double z,double size,double depth,double ry,double rz,double[] col){Font f=new Font("Segoe UI Black",Font.PLAIN,100);GlyphVector gv=f.createGlyphVector(new FontRenderContext(null,true,true),""+ch);Shape s=gv.getOutline();Rectangle2D b=s.getBounds2D();double k=size/100;
    double pad=6;int G=170;double cell=Math.max(b.getWidth(),b.getHeight())/ (G-20);int gx=(int)(b.getWidth()/cell)+20,gy=(int)(b.getHeight()/cell)+20;double x0=b.getX()-10*cell,y0=b.getY()-10*cell;
    List<double[]> sg=new ArrayList<>();double[] c=new double[6];double px=0,py=0,sx=0,sy=0;for(PathIterator it=s.getPathIterator(null,.1);!it.isDone();it.next()){int t=it.currentSegment(c);if(t==0){px=sx=c[0];py=sy=c[1];}else{double ex=t==4?sx:c[0],ey=t==4?sy:c[1];if(px!=ex||py!=ey)sg.add(new double[]{px,py,ex,ey});px=ex;py=ey;}}
    double[][] g=new double[gx+1][gy+1];for(int i=0;i<=gx;i++)for(int j=0;j<=gy;j++){double X=x0+i*cell,Y=y0+j*cell,m=1e9;for(double[] q:sg)m=Math.min(m,Line2D.ptSegDistSq(q[0],q[1],q[2],q[3],X,Y));m=Math.sqrt(m);g[i][j]=(s.contains(X,Y)?-m:m)*k;}
    double w=b.getWidth()*k,cx=b.getCenterX(),ck=cell*k,rd=.09;
    P p=new P(){double d(double X,double Y,double Z){double fx=(X/k+cx-x0)/cell,fy=(-Y/k-y0)/cell;fx=Math.max(0,Math.min(gx-1e-6,fx));fy=Math.max(0,Math.min(gy-1e-6,fy));int i=(int)fx,j=(int)fy;fx-=i;fy-=j;double q=(g[i][j]*(1-fx)+g[i+1][j]*fx)*(1-fy)+(g[i][j+1]*(1-fx)+g[i+1][j+1]*fx)*fy+rd;double e=Math.abs(Z)-depth+rd;return Math.hypot(Math.max(q,0),Math.max(e,0))+Math.min(Math.max(q,e),0)-rd;}
      double[] c(double X,double Y,double Z,double[] n){return col;}};
    p.at(x+w/2,y,z).rot(0,ry,rz).bound(-w/2-.01,-b.getMaxY()*k-.01,-depth,w/2+.01,-b.getY()*k+.01,depth);p.gloss=.13;put(p);return w;}
  // ---------- render
  static int EDGE=22;static double floorF=.02,floorG=.35;
  static double[] cam,tgt;static double fov=30,sx=0,sy=0;
  static int X0=0,X1=0;static int[] LAST;static double[] COVER;
  static void render(int W,int spp,File file)throws Exception{int HH=W*9/16;nn=0;final int xa=X0,xb=X1>0?X1:W;
    for(P p:prims)p.fin();ps=prims.toArray(new P[0]);nb=new double[2*ps.length][];nl=new int[2*ps.length];nr=new int[2*ps.length];build(0,ps.length);
    long t0=System.nanoTime();double[] f=norm(sub(tgt,cam)),r=norm(cross(f,v(0,1,0))),u=cross(r,f);double th=Math.tan(Math.toRadians(fov/2));
    double[][] im=new double[W*HH][];double[][] ax=new double[W*HH][];
    final double[][] IM=im;IntStream.range(0,HH).parallel().forEach(y->{Hit h=new Hit();for(int x=xa;x<xb;x++){SplittableRandom R=new SplittableRandom(y*99991L+x*7L+1);double[] s=new double[3];double[] au=new double[7];double[] bg=mix(bgTop,bgBot,ss(0,.75,y/(double)HH));
      double ox=R.nextDouble(),oy=R.nextDouble();int total=spp;double[] one=new double[7],q2=new double[7];for(int i=0;i<total;i++){double jx=ox+(i+1)*.7548776662,jy=oy+(i+1)*.5698402910;jx-=Math.floor(jx);jy-=Math.floor(jy);double px=((x+jx)/W*2-1)*th*16/9+sx,py=(1-(y+jy)/HH*2)*th+sy;Arrays.fill(one,0);double[] c=radiance(cam,norm(add(add(f,r,px),u,py)),R,h,bg,one);for(int k=0;k<3;k++)s[k]+=c[k];for(int k=0;k<7;k++){au[k]+=one[k];q2[k]+=one[k]*one[k];}
        if(i==spp-1&&total==spp){double va=0;for(int k=0;k<6;k++)va+=Math.max(0,q2[k]/spp-sq(au[k]/spp));if(va>.004)total=spp+EDGE;}}
      for(int k=0;k<3;k++)s[k]/=total;int n9=total;
      for(int k=0;k<7;k++)au[k]/=n9;IM[y*W+x]=s;ax[y*W+x]=au;}});
    // guided smoothing: only mixes pixels with the same colour of surface and the same direction
    for(int it=0;it<4;it++){final int st=1<<it;final double[][] in=im;double[][] out=new double[W*HH][];final double sc=(it==0?.5:.28);IntStream.range(0,HH).parallel().forEach(y->{for(int x=xa;x<xb;x++){int i=y*W+x;double[] c=in[i],q=ax[i];double ws=0;double[] s=new double[3];
        for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++){int X=x+dx*st,Y=y+dy*st;if(X<xa||Y<0||X>=xb||Y>=HH)continue;int j=Y*W+X;double[] e=in[j],g=ax[j];double da=0,dn=0,dc=0;for(int k=0;k<3;k++){da+=sq(q[k]-g[k]);dn+=sq(q[3+k]-g[3+k]);dc+=sq(c[k]/(1+c[k])-e[k]/(1+e[k]));}
          double w=Math.exp(-(dx*dx+dy*dy)/3.-da/.0006-dn/.02-dc/(sc*sc*40./spp));ws+=w;for(int k=0;k<3;k++)s[k]+=w*e[k];}for(int k=0;k<3;k++)s[k]/=ws;out[i]=s;}});im=out;}
    BufferedImage o=new BufferedImage(xb-xa,HH,1);LAST=new int[(xb-xa)*HH];COVER=new double[LAST.length];for(int i=0;i<W*HH;i++){if(i%W<xa||i%W>=xb)continue;int c=0;for(int k=0;k<3;k++){double q=im[i][k];q=q<.6?q:.6+.4*(1-Math.exp(-(q-.6)/.4));q=q<=.0031308?12.92*q:1.055*Math.pow(q,1/2.4)-.055;c=c<<8|(int)Math.max(0,Math.min(255,q*255+.5));}o.setRGB(i%W-xa,i/W,c);int j=i/W*(xb-xa)+i%W-xa;LAST[j]=c;COVER[j]=ax[i][6];}
    if(file!=null)javax.imageio.ImageIO.write(o,file.getName().endsWith("jpg")?"jpg":"png",file);}
}
