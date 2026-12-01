import numpy as np,wave,pathlib,subprocess,tempfile,sys
project=pathlib.Path(__file__).resolve().parents[2]
root=project/'android/app/src/main/assets/cosma/audio';root.mkdir(exist_ok=True)
def save(path,data,rate=22050):
 with wave.open(str(path),'wb') as w:w.setnchannels(1 if data.ndim==1 else data.shape[1]);w.setsampwidth(2);w.setframerate(rate);w.writeframes((np.clip(data,-1,1)*32767).astype('<i2').tobytes())
pcm=pathlib.Path(tempfile.gettempdir())/'armpple-droplet.pcm'
source=pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else project/'cosma/embedded/audio-source/water-droplet-drip.mp3'
subprocess.run(['ffmpeg','-v','error','-y','-i',str(source),'-ar','22050','-ac','1','-f','f32le',str(pcm)],check=True)
x=np.fromfile(str(pcm),dtype='<f4');x*=.60/max(abs(x).max(),1e-9);fade=min(150,len(x)//8);x[:fade]*=np.linspace(0,1,fade);x[-fade:]*=np.linspace(1,0,fade);save(root/'touch-bubble.wav',x)
# Friendly original rising glass chord, synchronized with the logo's light sweep.
r=22050;t=np.arange(int(r*1.05))/r;b=np.zeros(len(t))
for k,f in enumerate([261.6256,391.9954,523.2511,659.2551]):
 dt=t-k*.055;mask=dt>=0;u=dt[mask];env=(1-np.exp(-u/0.008))*np.exp(-u/(.25+.04*k));b[mask]+=env*(np.sin(2*np.pi*f*u)+.08*np.sin(4*np.pi*f*u))
b*=np.minimum(1,(1.05-t)/.23);b*=.45/max(abs(b).max(),1e-9);save(root/'archive-boot.wav',b)

pcm.unlink(missing_ok=True)
print("Touch bubble and original boot chord generated.")
