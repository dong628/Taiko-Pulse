"""Single glassy menu clicks with a short, filtered noise transient."""
import wave, math, struct, random
from pathlib import Path
for name,f in [('select',1630),('accept',2190)]:
    rng=random.Random(f)
    v=0
    data=[]
    for i in range(4320):
        t=i/48000
        v=.55*v+.45*rng.uniform(-1,1)
        tick=.28*v*math.exp(-t/.003)+.24*math.sin(math.tau*f*(t+.00035*(1-math.exp(-t/.004))))*math.exp(-t/.011)
        data.append(int(tick*30000*min(1,i/12)))
    with wave.open(str(Path(__file__).resolve().parents[1]/'app/src/main/res/raw'/f'{name}.wav'),'wb') as w:
        w.setparams((1,2,48000,0,'NONE',''))
        w.writeframes(struct.pack('<4320h',*data))
