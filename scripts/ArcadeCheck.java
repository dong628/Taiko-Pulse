import dev.taiko.app.*;
import java.util.*;
import java.nio.file.*;

class ArcadeCheck {
    static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        var notes = Collections.nCopies(100, new Note(0,1,1,false,0,0,-1,0));
        for (String name : List.of("Easy","Normal","Hard","Oni","Edit","4")) {
            var game = new Arcade(new Chart(name,"10",notes,1000,null),null);
            int line = switch(name) { case "Easy" -> 60; case "Normal","Hard" -> 70; default -> 80; };
            check(game.getClearAt()==line && game.getUnit()==10000);
            game.miss();
            check(game.getPercent()==0 && !game.getCleared());
            check(game.hit(false)==5000);
            double partial=game.getSoul();
            game.reset();
            check(game.hit(true)==10000 && partial<game.getSoul());
            for(int i=0;i<100;i++)game.hit(true);
            check(game.getPercent()==100 && game.getCleared());
            game.miss();
            check(game.getPercent()<100);
            for(int i=0;i<200;i++)game.miss();
            check(game.getPercent()==0);
            game.hit(true);game.reset();
            check(game.getPercent()==0);
        }
        for(String path:args){
            var song=Tja.INSTANCE.parse(Files.readAllBytes(Path.of(path)));
            for(var chart:song.getCharts()){
                var game=new Arcade(chart,null);
                int score=0;
                for(var n:chart.getNotes()){
                    if(n.getType()>=1 && n.getType()<=4)score+=game.hit(true);
                    else if(n.getType()>=7)score+=100*n.getTarget();
                }
                check(game.getPercent()==100);
                System.out.printf("%s unit=%d line=%d score without yellow rolls=%d%n",chart.getName(),game.getUnit(),game.getClearAt(),score);
            }
        }
        System.out.println("Arcade checks passed");
    }
}
