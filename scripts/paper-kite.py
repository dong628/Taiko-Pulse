"""Render the menu mix from the original clean master and the fixed 120 BPM Oni chart."""
from array import array
from pathlib import Path
import subprocess
import wave

main = Path('app/src/main')
assets = main / 'assets/originals/paper_kite'
rate = 48000

def pcm(path, channels):
    with wave.open(str(path)) as src:
        assert (src.getframerate(), src.getsampwidth(), src.getnchannels()) == (rate, 2, channels)
        return array('h', src.readframes(src.getnframes()))

mix = pcm('dist/PulseMusic/PaperKite-Clean.wav', 2)
sounds = [pcm(main / f'res/raw/{name}.wav', 1) for name in ('skin', 'rim')]
chart = (assets / 'PaperKite.tja').read_text()
assert 'BPM:120\n' in chart and 'OFFSET:-0.010\n' in chart
oni = chart.split('COURSE:Oni')[1].split('#START')[1].split('#END')[0]
bars = [line[:-1] for line in oni.splitlines() if line.endswith(',')]
assert len(bars) == 64 and len(mix) == 128 * rate * 2
count = 0
for bar, notes in enumerate(bars):
    for step, note in enumerate(notes):
        if note not in '1234':
            continue
        count += 1
        start = rate // 100 + bar * rate * 2 + step * rate * 2 // len(notes)
        gain = .19 if note in '34' else .145 if step == 0 else .115
        if bar < 8:
            gain *= .7
        if note in '24':
            gain *= .85
        for n, value in enumerate(sounds[(int(note)-1) % 2]):
            i = (start + n) * 2 % len(mix)
            hit = round(value * gain)
            mix[i] += hit
            mix[i+1] += hit
print(count, 'hits, peak', max(max(mix), -min(mix)))
subprocess.run(['ffmpeg','-v','error','-y','-f','s16le','-ar',str(rate),'-ac','2','-i','-',
                '-c:a','libvorbis','-q:a','6',str(assets/'Menu.ogg')],input=mix.tobytes(),check=True)
