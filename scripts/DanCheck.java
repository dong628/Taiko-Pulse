import dev.taiko.app.*;
import java.util.*;

class DanCheck {
    static Results result(int ok,int miss,int roll){
        return new Results(10000,100,ok,miss,100,roll,0,0,0.,100,100,new int[0]);
    }
    static void check(boolean condition){
        if(!condition)throw new AssertionError();
    }
    public static void main(String[] args){
        var miss=new Rule("Miss",List.of(new Limit(3,1)));
        var roll=new Rule("Roll",List.of(new Limit(84,109),new Limit(38,49),new Limit(49,59)));
        var clean=result(0,0,109);
        var all=List.of(clean,result(0,0,49),result(0,0,59));
        check(roll.check(all,true) && miss.check(all,true));
        check(!roll.check(List.of(clean,result(0,0,37),clean),false));
        var edge=List.of(clean,result(0,1,38),result(0,1,49));
        check(miss.check(edge,false) && !miss.check(edge,true));
        check(!miss.check(List.of(clean,result(0,1,38),result(0,2,49)),false));
        check(roll.check(edge,false) && !roll.check(edge,true));
        check(new Rule("HitCount",List.of(new Limit(209,210))).check(List.of(clean),false));
        check(ResultsKt.finishMark(edge)==null);
        check("AP".equals(ResultsKt.finishMark(all)));
        check("FC".equals(ResultsKt.finishMark(List.of(clean,result(1,0,50),clean))));
        check(ResultsKt.finishMark(List.of())==null);
        System.out.println("Dan thresholds and finish marks OK");
    }
}
