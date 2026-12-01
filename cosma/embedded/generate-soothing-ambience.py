import numpy as np,wave,pathlib
rate=22050;period=64;n=rate*period;mix=np.zeros((n,2),dtype=np.float64)
chords=[[36,43,47,50,52],[29,41,45,48,52],[33,40,43,48],[31,38,45,48]]
for ci,notes in enumerate(chords):
 notes=[n+12 for n in notes]
 duration=26;tt=np.arange(duration*rate)/rate;env=np.ones(len(tt));attack=8;release=12
 env[tt<attack]=np.sin(tt[tt<attack]/attack*np.pi/2)**2
 end=tt>duration-release;env[end]=np.cos((tt[end]-(duration-release))/release*np.pi/2)**2
 voice=np.zeros((len(tt),2))
 for ni,note in enumerate(notes):
  fundamental=440*2**((note-69)/12)
  for side in range(2):
   for detune,gain in [(-3,.5),(3,.5)]:
    f=fundamental*2**((detune+(side-.5)*1.2)/1200);phase=.4*ni+.13*side
    # Smooth, dark analog-pad spectrum; no bright buzz or exposed beating partials.
    tone=np.sin(2*np.pi*f*tt+phase)+.11*np.sin(2*np.pi*2*f*tt+phase)+.025*np.sin(2*np.pi*3*f*tt)
    voice[:,side]+=tone*gain*(.85 if ni==0 else .34)
 voice*=env[:,None]*.075
 idx=(np.arange(len(tt))+ci*16*rate)%n;np.add.at(mix,idx,voice)
# Circular, diffuse echo tail joins naturally across the loop boundary.
wet=mix.copy()
for delay,gain in [(.193,.18),(.317,.13),(.479,.10),(.733,.07),(1.113,.05),(1.659,.035)]:
 wet+=np.roll(mix[:,::-1],int(delay*rate),axis=0)*gain
# Warm 700 Hz rolloff, remove subsonics and DC without a hard transient at the seam.
freq=np.fft.rfftfreq(n,1/rate);spectrum=np.fft.rfft(wet,axis=0);flt=(1-np.exp(-(freq/28)**4))/np.sqrt(1+(freq/700)**6);spectrum*=flt[:,None];wet=np.fft.irfft(spectrum,n=n,axis=0)
wet*=min(.10/np.sqrt(np.mean(wet**2)),.40/np.max(abs(wet)))
pcm=(wet*32767).astype('<i2');p=pathlib.Path(__file__).resolve().parents[2]/'android/app/src/main/assets/cosma/audio/archive-room.wav'
with wave.open(str(p),'wb') as w:w.setnchannels(2);w.setsampwidth(2);w.setframerate(rate);w.writeframes(pcm.tobytes())
print('Soothing pad loop:',period,'seconds; peak',round(float(np.max(abs(wet))),4),'RMS',round(float(np.sqrt(np.mean(wet**2))),4),'seam step',round(float(abs(wet[0]-wet[-1]).max()),6))
