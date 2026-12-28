import dev.taiko.app.*;
import java.util.*;

class PracticeCheck {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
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
        var clock=new PlaybackClock();
        clock.reset(0,0);
        double previous=0;
        for(int t=1;t<=2000;t++){
            double before=clock.at(t);
            if(t%50==0)clock.sync(t,t-55.);
            double current=clock.at(t);
            check(before==current && current-previous>.87 && current-previous<1.13);
            previous=current;
        }
        check(Math.abs(clock.at(2000)-1945)<1);
        clock.reset(2000,500);
        check(clock.at(2010)==510);
        check(!seq.hit(false) && seq.getCursor()==0 && seq.getMistakes()==1);
        check(seq.hit(true) && seq.getCursor()==1);
        check(seq.hit(false) && seq.getCursor()==0 && seq.getRound()==2);
        var scores=new BestScores(Map.of("ac16.a.b.tja.3.8.0",123,"ac16.a.b.tja.3.8.0.combo",999));
        check(scores.get("a.b.tja",new Difficulty("鬼","8"))==123);
        check(scores.get("a.b.tja",new Difficulty("裏","8"))==null);
        System.out.println("Practice and records OK");
    }
}
