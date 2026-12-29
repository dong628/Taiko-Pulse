import dev.taiko.app.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

class LifeCheck {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var presets=LifeChallenge.Companion.getPresets();
        check(presets.equals(List.of(0,1,5,10,50,100)));
        for(int ok:presets)for(int miss:presets){
            var life=new LifeChallenge(ok,miss);
            check(life.getEnabled()==(ok!=0 || miss!=0));
            for(int a=0;a<=101;a++)for(int b=0;b<=101;b++){
                boolean exhausted=(ok!=0 && a>=ok)||(miss!=0 && b>=miss);
                check(life.exhausted(a,b)==exhausted);
                check(life.shouldStop(LifeAction.RETRY,a,b)==exhausted);
                check(life.shouldStop(LifeAction.END,a,b)==exhausted);
                check(!life.shouldStop(LifeAction.CONTINUE,a,b));
            }
            check(!life.exhausted(0,0));
        }
        check(!new LifeChallenge(-1,3).getEnabled());
        check(LifeAction.Companion.from(0)==LifeAction.RETRY);
        var normal=TimingWindows.DEFAULT;
        var strict=TimingWindows.STRICT;
        for(double sign:new double[]{-1,1}){
            check(normal.tap(sign*50)==TapGrade.GOOD);
            check(normal.tap(sign*50.001)==TapGrade.OK);
            check(normal.tap(sign*100)==TapGrade.OK);
            check(normal.tap(sign*100.001)==TapGrade.OUTSIDE);
            for(double rate:new double[]{.5,.75,.85,.9,1,1.1,1.25,1.5}){
                double target=147008.43;
                double[] limits={25.025,25.026,75.075,75.076,108.442,108.443};
                TapGrade[] expected={TapGrade.GOOD,TapGrade.OK,TapGrade.OK,TapGrade.MISS,TapGrade.MISS,TapGrade.OUTSIDE};
                for(int i=0;i<limits.length;i++){
                    double time=target+sign*limits[i]*rate;
                    check(strict.tap((time-target)/rate)==expected[i]);
                }
            }
        }
        check(!strict.expired(-110) && !strict.expired(108.442) && strict.expired(108.443));
        check(!normal.expired(100) && normal.expired(100.001));
        var partial=new Results(50000,100,1,0,101,0,1,0,54.,100,80,new int[21]);
        partial.setEndedEarly(true);
        check(ResultsKt.finishMark(List.of(partial))==null);
        check(partial.getRating().equals("–"));
        System.out.println("Timing boundaries, HP actions and early result checks OK");
        for(boolean accent:new boolean[]{false,true}){
            byte[] data=CalibrationClickKt.calibrationClick(600,accent);
            check(data.length==57600);
            var samples=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            int peak=0,onset=-1,positive=0;
            for(int i=0;i<samples.limit();i++){
                int x=samples.get(i);
                peak=Math.max(peak,Math.abs(x));
                if(onset<0 && x!=0)onset=i;
                if(i>0 && x>0 && samples.get(i-1)<=0)positive++;
            }
            check(onset==14401);
            check(peak<32767 && (accent?peak>24000:peak<=21000));
            check(positive==(accent?55:47));
            System.out.printf("accent=%s first nonzero=%d peak=%d cycles=%d%n",accent,onset,peak,positive);
        }
        System.out.println("36 life combinations and calibration PCM OK");
    }
}
