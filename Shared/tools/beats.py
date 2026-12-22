from pathlib import Path
import numpy as np, subprocess as sp
assets=Path(__file__).resolve().parents[1]/'assets'
sr=32000
def render(i,bpm,key):
 rng=np.random.default_rng(i)
 step=15/bpm
 out=np.zeros(int(sr*step*16*24))
 def tone(j,length,vol,f,kind):
  start=int(j*step*sr)
  a=out[start:start+int(sr*length)]
  t=np.arange(len(a))/sr
  p=t*6.283*f
  noise=rng.normal(size=len(t))
  if kind=='kick': x=np.sin(305*t+43*(1-np.exp(-42*t)))*np.exp(-12*t)
  if kind=='snare': x=(noise*.44+np.sin(t*1250)*.4)*np.exp(-19*t)
  if kind=='hat': x=np.diff(noise,prepend=0)*np.exp(-75*t)
  if kind=='bass': x=np.tanh(1.9*np.sin(p)+.43*np.sin(p*2))*np.exp(-2*t)
  if kind=='bell': x=(np.sin(p+1.3*np.sin(p*2)*np.exp(-12*t))+.25*np.sin(p*1.005))*np.exp(-4*t)
  if kind=='pad': x=(np.sin(p)+np.sin(p*.996)+np.sin(p*2.002)*.25)*np.minimum(t*4,1)*np.exp(-1*t)
  a+=vol*x*np.clip((length-t)*60,0,1)*np.clip(t*700,0,1)
 for b in range(24):
  root=key*2**([[0,-4,3,-2],[0,3,-2,-4],[0,-2,-4,-4]][i%3][b%4]/12)
  def hit(k,*args): tone(b*16+k,*args)
  for n in [0,7,3 if root==key else 4,14]: hit(0,step*18,.046,root*4*2**(n/12),'pad')
  for k in [[0,3,7,10,14],[0,6,10,13],[0,2,5,8,11,14]][i%3]:
   if b%8 in [4,5] and k%2: continue
   freq=key*8*2**(rng.choice([0,3,7,10,12,15])/12)
   hit(k,.95,.135,freq,'bell')
   hit(k+3,.8,.046,freq,'bell')
  if b in [7,16,17]:continue
  for k in ([0,4,8,12] if bpm>115 else [0,6,10,11.5] if b%2 else [0,3,7,10]):
   hit(k,.42,.85,0,'kick')
   hit(k+.55,step*2.4,.39,root,'bass')
  for k in [4,12]:hit(k,.27,.53,0,'snare')
  for k in range(16):
   if k%2==0 or b%4==3: hit(k,.1,.043 if k%4!=2 else .088,0,'hat')
 out[-sr:]*=np.linspace(1,0,sr)
 sp.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(sr),'-i','-','-b:a','112k',assets/f'{i}.mp3'],input=np.tanh(out*1.25).astype('f').tobytes(),check=True)
for i,(b,k) in enumerate([(92,55),(128,46.25),(136,49),(84,52),(108,61.74),(142,43.65)]):
 if i!=1:render(i,b,k) # Track 1 is the bundled MP4.
