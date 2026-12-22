void main(){
    int i=id/40,j=id%40;
    float u=float(i)*PI/120.;
    vec3 p;
    if(pass==0){
        float r=.57+.21*cos(3.*u+t*.55);
        float tube=.098+.044*cos(6.*u-t*2.)+.105*levels[i/24];
        float v=u*5.+float(j)*PI/20.+t;
        p=vec3(dir(2.*u)*(r+tube*cos(v)),.32*sin(3.*u+t*.55)+tube*sin(v));
    }else if(pass==1){
        float lat=(float(j)-19.5)*PI/40.;
        float r=.57+.072*sin(7.*u+lat*4.+t*3.)*cos(lat*5.-t)+.14*levels[j/4]+.04*cos(11.*lat+t);
        p=vec3(cos(u)*cos(lat),sin(lat),sin(u)*cos(lat))*r;
    }else{
        float x=float(i-120)/95.,z=float(j-20)/20.;
        float d=x-.42*sin(z*3.+t);
        p=vec3(x,.15*sin(6.*x+z*4.+t*2.)+.07*cos(10.*z-t*2.)-(.25+.34*levels[i/24])*exp(-5.*d*d)+.16,z);
    }
    p.xz=turn(p.xz,.15+spin+t*.32);
    p.yz=turn(p.yz,.32+tilt+.28*sin(t*.63));
    float depth=clamp(4.+p.z*5.,0.,8.);
    bool bright=(j+i/6)%10==0;
    float opacity=(32.+depth*24.+mid*45.+(bright?32.:0.))/255.;
    drawAt(p.xy*(430.+bass*55.)/(1.04-p.z*.29),bright?vec3(1.,.95,.86):accent,opacity,2.+depth*.45+air*1.6+(bright?.7:0.));
}
