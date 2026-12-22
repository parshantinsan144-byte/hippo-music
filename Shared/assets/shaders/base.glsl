#version 300 es
precision highp float;
precision highp int;
uniform vec2 viewSize,angles;
uniform float t,levels[10];
uniform vec3 accent;
uniform int pass;
out lowp vec4 color;
out mediump vec2 uv;
const float PI=3.14159265;
const float TAU=6.28318531;
#define bass ((levels[0]+levels[1]+levels[2])/3.)
#define mid ((levels[4]+levels[5])*.5)
#define air levels[8]
#define id gl_VertexID
#define row gl_InstanceID
#define spin angles.x
#define tilt angles.y
vec2 dir(float a){return vec2(cos(a),sin(a));}
vec2 turn(vec2 p,float a){vec2 d=dir(a);return p*d.x+vec2(-p.y,p.x)*d.y;}
float hash(int i){
    uint n=uint(i)*747796405u+2891336453u;
    n=((n>>((n>>28u)+4u))^n)*277803737u;
    return float((n>>22u)^n)/4294967296.;
}
float unit(){return min(viewSize.x,viewSize.y)*.001;}
void drawAt(vec2 pt,vec3 rgb,float alpha,float diameter){
    gl_Position=vec4(pt*unit()*vec2(2.,-2.)/viewSize,0.,1.);
    gl_PointSize=max(1.,unit()*diameter);
    color=vec4(rgb,alpha);
    uv=vec2(0.);
}
void sprite(vec2 center,vec2 extent,vec3 rgb,float alpha){
    vec2 p=vec2(id%2,id/2)*2.-1.;
    drawAt(center+p*extent,rgb,alpha,1.);
    uv=p;
}
