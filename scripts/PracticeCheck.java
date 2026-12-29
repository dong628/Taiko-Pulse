import dev.taiko.app.*;
import java.util.*;

class PracticeCheck {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        for(int beat=0;beat<16;beat++){
            int t=beat*600+300;
            Integer delta=PlaybackClockKt.fourthBeatDelta(t,600,beat-1,600);
            if(beat%4==3){
                check(delta==0);
                check(PlaybackClockKt.fourthBeatDelta(t-31,600,beat-4,2369)==-31);
                check(PlaybackClockKt.fourthBeatDelta(t+29,600,beat-4,2429)==29);
                check(PlaybackClockKt.fourthBeatDelta(t+75,600,beat,75)==null);
                check(PlaybackClockKt.fourthBeatDelta(t+270,600,beat-4,2670)==null);
            }else check(delta==null);
        }
        var variable=Tja.INSTANCE.parse("""
            BPM:157.5
            COURSE:3
            LEVEL:8
            #START
            #SCROLL 2
            1000,
            #BPMCHANGE 210
            #SCROLL 0.5
            5008,
            #END
            """.getBytes()).getCharts().get(0);
        check(variable.getBaseBpm()==157.5);
        check(new PracticeSheet(variable).getChart().getBaseBpm()==157.5);
        for(var note:variable.getNotes()){
            check(variable.scrollSpeed(note,true)==157.5/240000);
            check(variable.scrollSpeed(note,false)==note.getSpeed());
        }
        check(variable.getNotes().stream().anyMatch(n->n.getSpeed()==315./240000));
        check(variable.getNotes().stream().anyMatch(n->n.getSpeed()==105./240000));
        String tja="""
            BPM:120
            COURSE:3
            LEVEL:8.0
            #START
            1200,
            #BARLINEOFF
            #MEASURE 2/4
            5000,
            #BPMCHANGE 240
            0812,
            #END
            """;
        var chart=Tja.INSTANCE.parse(tja.getBytes()).getCharts().get(0);
        var s=new PracticeSheet(chart);
        check(s.getBars().size()==3 && s.getBars().get(0)==0. && s.getBars().get(1)==2000. && s.getBars().get(2)==3000.);
        s.select(2);
        check(s.notes().size()==3 && s.range().getFirst()==3000 && s.range().getLast()==3500);
        s.select(1);
        check(s.getFirst()==1 && s.getLast()==2 && s.notes().size()==3);
        s.reset();s.select(0);
        var seq=new HandSequence(s.notes());
        check(Math.abs(seq.distance(0,1,1)-.25)<1e-9);
        check(Math.abs(seq.distance(0,1,2)-.50)<1e-9);
        var perf=new Performance(6000);
        perf.mark(500,0);perf.mark(1000,1);perf.mark(1049,2);perf.mark(1050,2);
        check(Arrays.equals(perf.counts(20,10),new int[]{1,1,1}));
        check(perf.span(20,10).equals(perf.span(10,20)));
        check(perf.span(0,119).getLast()==6000);
        check(s.selectClip(perf.span(10,20)));
        check(s.range().getFirst()==500 && s.range().getLast()==1050);
        check(s.notes().size()==1 && s.notes().get(0).getType()==2);
        check(!s.selectClip(perf.span(30,31)));
        check(s.selectClip(perf.span(59,61)) && s.getFirst()==1 && s.getLast()==2);
        check(s.notes().size()==1 && s.notes().get(0).getType()==5);
        s.select(2);
        check(s.getClip()==null && s.range().getFirst()==3000);
        for(double rate:new double[]{.50,.75,.85,.9,1,1.1,1.25,1.5}){
            for(double start:new double[]{-500,0,10,1500,3000,4750,65000}){
                var lead=new PracticeLead(start,rate,List.of(),1,0);
                check(lead.getOrigin()>=0 && lead.getSilence()>=0);
                check(Math.abs(lead.getSilence()+(start-lead.getOrigin())/rate-3000)<=.51);
                if(start>=rate*3000)check(lead.getSilence()==0);
            }
        }
        // No part of a note may be visible when the count-in ends.
        for(double rate:new double[]{.5,1,1.5}){
            for(double start:new double[]{0,1500,16010}){
                for(double scroll:new double[]{.25,1,4,1/rate}){
                    var notes=List.of(new Note(start,1,.0005,false),new Note(start+125,3,.00025,false),
                        new Note(start+500,5,.00075,false));
                    var lead=new PracticeLead(start,rate,notes,scroll,-62);
                    double entry=lead.getEntry();
                    check(Math.abs(lead.getSilence()+(entry-lead.getOrigin())/rate-3000)<=.51);
                    double leftmost=Double.POSITIVE_INFINITY;
                    for(var note:notes){
                        double x=PracticeLead.LINE+(note.getTime()-entry-62*rate)*note.getSpeed()*scroll;
                        check(x>=1.0459);
                        leftmost=Math.min(leftmost,x);
                    }
                    check(Math.abs(leftmost-1.046)<.0001);
                }
            }
        }
        UiLanguageKt.setEnglish(true);
        check(UiLanguageKt.iconLabel("设置").equals("Settings"));
        check(UiLanguageKt.courseLabel("鬼").equals("Oni"));
        check(DifficultyKt.difficulty(chart).getCourse().equals("鬼"));
        UiLanguageKt.setEnglish(false);
        check(UiLanguageKt.iconLabel("设置").equals("设置"));
        var taps=new PauseTaps();
        check(!taps.tap(1000) && !taps.tap(1451) && taps.tap(1651));
        check(!taps.armed(1700) && !taps.tap(1800));
        taps.clear();
        check(!taps.tap(1850));
        var stats=new PlayerStats();
        for(int tier=0;tier<=3;tier++)stats.add(new Difficulty("鬼","8"),tier);
        stats.add(new Difficulty("裏","8"),3);
        var oni=stats.getByCourse().get("鬼");
        check(oni.getTotal()==4 && oni.getClear()==3 && oni.getFc()==2 && oni.getAp()==1);
        check(stats.getTotal().getAp()==2 && stats.getByLevel().size()==2);
        var clock=new PlaybackClock();
        for(int lag:new int[]{0,55,120,240,480}){
            for(double rate:new double[]{.5,.75,1,1.25,1.5}){
                clock.prime(0,0);
                double previous=0;
                for(int t=1;t<=3200;t++){
                    boolean locked=clock.getLocked();
                    double before=clock.at(t);
                    if(t%8==0)clock.sync(t-3,Math.round(Math.max(0,t-3-lag)*rate)/rate,t);
                    double current=clock.at(t);
                    if(locked)check(before==current && current-previous>.9599 && current-previous<1.0401);
                    if(t<=lag)check(current==0);
                    if(t>lag+20)check(Math.abs(current-(t-lag))<2);
                    previous=current;
                }
            }
        }
        clock.prime(0,0);
        clock.sync(1,12,3);
        clock.sync(80,12,85);
        check(!clock.getLocked() && clock.at(90)==0);
        clock.sync(120,20,125);
        check(clock.at(130)==30);
        clock.prime(4000,500);
        clock.sync(3990,3500,4002);
        clock.sync(4010,500,4012);
        check(!clock.getLocked() && clock.at(4012)==500);
        clock.sync(4040,510,4046);
        check(clock.getLocked() && clock.at(4046)==516);
        check(clock.at(4040)==510);
        for(int i=0;i<80;i++){
            int click=PlaybackClockKt.clickTime(i,600);
            check(click==300+i*600);
            check(PlaybackClockKt.clickBeat(click-1,600)==i-1);
            check(PlaybackClockKt.clickBeat(click,600)==i);
            if(i%4==3)check(PlaybackClockKt.fourthBeatDelta(click,600,-1,1000)==0);
        }
        for(int offset:new int[]{-150,0,70}){
            int delay=42;
            int judge=PlaybackClockKt.calibratedJudge(delay,offset);
            check(delay-offset-judge==0);
        }
        check(!seq.hit(false) && seq.getCursor()==0 && seq.getMistakes()==1);
        check(seq.hit(true) && seq.getCursor()==1);
        check(seq.hit(false) && seq.getCursor()==0 && seq.getRound()==2);
        var scores=new BestScores(Map.of("ac16.a.b.tja.3.8.0",123,"ac16.a.b.tja.3.8.0.combo",999));
        check(scores.get("a.b.tja",new Difficulty("鬼","8"))==123);
        check(scores.get("a.b.tja",new Difficulty("裏","8"))==null);
        System.out.println("Practice and records OK");
    }
}
