void main(){
    if(pass==0){sprite(vec2(0.),vec2(450.),vec3(1.,.11,.61),.23);return;}
    if(pass==3){sprite(vec2(0.),vec2(95.),vec3(1.,.79,.44),.88);return;}
    vec2 pos;
    vec3 rgb;
    float opacity,size;
    if(pass==4){
        pos=sqrt(float(id))*3.6*dir(float(id)*2.4+t);
        rgb=vec3(1.,.94,.69);opacity=1.;size=5.;
    }else{
        int leaf=pass==1?row/23:row/6;
        int j=pass==1?row%23:(row%6)*4;
        int layer=leaf<10?0:leaf<19?1:leaf<27?2:leaf<34?3:4;
        leaf-=layer*(21-layer)/2;
        float L=float(layer),q=float(j)/11.-1.;
        float u=pass==1?float(id)/52.:float(id*7)/52.;
        float a=L*.51+tilt*.37+float(1-2*(layer%2))*(.12*sin(t*.6)+.02*t)+float(leaf)*TAU/(10.-L);
        float reach=(425.-69.*L)*(1.+.09*bass);
        float fold=sin(u*PI);
        float r=reach*(.94+.08*sin(a*3.+t)+.19*levels[leaf])*(.06+.94*u-.12*q*q*u);
        float theta=a+.5*u+.22*sin(u*PI+t*.36+L)+q*fold*(.42+L*.032)+.07*tilt;
        pos=r*dir(theta)+vec2(0.,fold*cos(a+q+tilt)*reach*.14);
        const vec3 colors[5]=vec3[5](vec3(.51,.35,1.),vec3(.92,.25,.85),vec3(1.,.36,.57),vec3(1.,.54,.35),vec3(1.,.81,.52));
        rgb=pass==1?colors[layer]:vec3(1.,.91,1.);
        opacity=pass==1?((j%5==0?.86:.42)+.2*mid):.40+.45*u;
        size=3.5;
    }
    pos.y*=.91+.09*cos(tilt*2.);
    drawAt(turn(pos,spin*PI/3.+t*PI/30.),rgb,opacity,size);
}
