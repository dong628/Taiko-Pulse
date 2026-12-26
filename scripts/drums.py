"""Render original, single-hit membrane and rim effects for the native mixer."""
import math, random, struct, wave
from pathlib import Path
root=Path(__file__).resolve().parents[1]/'app/src/main/res/raw'
for rim in (False,True):
    rng=random.Random(803+rim)
    modes=([(428,.033,.29),(746,.028,.46),(1157,.024,.39),(1700,.015,.30),
            (2552,.011,.23),(3660,.008,.12),(186,.045,.18)] if rim else
           [(94,.115,.45),(151,.083,.62),(204,.073,.35),(248,.045,.20),
            (306,.047,.22),(406,.030,.16),(571,.021,.15),(883,.016,.10)])
    pcm=[]
    low=mid=0
    count=9600 if rim else 23040
    for i in range(count):
        t=i/48000
        contact=rng.uniform(-1,1)
        low+=.13*(contact-low)
        mid+=.55*(contact-mid)
        hit=(mid-low)*math.exp(-t/(.005 if rim else .0035))
        bend=(.00023 if rim else .004)*(1-math.exp(-t/.009))
        body=sum(a*math.sin(math.tau*f*(t+bend)+j*.35)*math.exp(-t/decay)
                 for j,(f,decay,a) in enumerate(modes))
        value=math.tanh(.97*body+hit*(1.25 if rim else .86))
        pcm.append(round(27700*value*min(1,(count-i)/960)))
    with wave.open(str(root/('rim.wav' if rim else 'skin.wav')),'wb') as out:
        out.setparams((1,2,48000,0,'NONE',''))
        out.writeframes(struct.pack('<%dh'%count,*pcm))
