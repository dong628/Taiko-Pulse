import dev.taiko.app.*;
import java.nio.file.*;
import java.util.*;
class LibraryCheck {
 public static void main(String[] args)throws Exception{
  var sample=Tja.INSTANCE.parse(("TITLE:Check\nWAVE:silent.wav\nBPM:120\nCOURSE:Oni\nLEVEL:8\n#START\n1,\n#BARLINEOFF\n#MEASURE 3/4\n2,\n#BARLINEON\n#BPMCHANGE 240\n3,\n4,\n#END").getBytes());
  var lines=sample.getCharts().get(0).getNotes().stream().filter(n->n.getType()==-1).map(n->n.getTime()+0.0).toList();
  if(!lines.equals(List.of(0.0,3500.0,4250.0)))throw new AssertionError(lines);
  var base=sample.getCharts().get(0);
  var tiny=ResultsKt.arrange(base,1,true).getNotes().stream().map(Note::getType).toList();
  if(!tiny.equals(List.of(-1,2,1,-1,2,-1,1)))throw new AssertionError(tiny);
  if(base.getNotes().get(6).getType()!=4)throw new AssertionError("mutated chart");
  int[] thresholds={100,98,95,90,80,70,69};
  String[] grades={"SSS","SS","S","A","B","C","D"};
  for(int i=0;i<thresholds.length;i++){
    var r=new Results(0,thresholds[i],0,100-thresholds[i],0,0,0,0,0,0,80,new int[21]);
    if(!grades[i].equals(r.getRating()))throw new AssertionError(r.getRating());
  }
  var timed=Tja.INSTANCE.parse(("TITLE:Roll\nWAVE:silent.wav\nBPM:120\nCOURSE:Oni\nLEVEL:8\nBALLOON:3\n#START\n#SCROLL 3\n50\n#BPMCHANGE 240\n00,\n8,\n7008,\n#END").getBytes());
  var rolls=timed.getCharts().get(0).getNotes().stream().filter(n->n.getType()>=5).toList();
  var multipliers=List.of(1,2,4,8,8);
  for(int i=0;i<5;i++){
    var plan=PerformanceKt.rollTimes(rolls.get(0),DifficultyKt.getCourses().get(i),1);
    int m=multipliers.get(i);
    if(plan.size()!=4*m || plan.get(2*m)!=1000.0 || plan.get(1)!=500.0/m)throw new AssertionError(plan);
  }
  if(PerformanceKt.rollTimes(rolls.get(1),"鬼",1).size()!=3)throw new AssertionError("balloon cap");
  var timeline=new Performance(120000);
  timeline.mark(-30,0);timeline.mark(1000,1);timeline.mark(120000,2);
  var bins=timeline.getBins();
  if(bins[0][0]!=1 || bins[1][1]!=1 || bins[119][2]!=1)throw new AssertionError("segments");
  timeline.clear();
  if(bins[119][2]!=0)throw new AssertionError("replay");
  System.out.println("Roll and performance checks passed");
  var testForks=List.of(new Fork(1000,800,"p",60,90,Set.of()),new Fork(2000,1800,"r",1,2,Set.of(2)),new Fork(3000,2800,"r",5,6,Set.of()));
  var route=new Route(new Branches(testForks,List.of(1100.0),List.of()),1);
  route.judge(1);route.judge(2);route.update(900);
  if(route.getPath()!=1)throw new AssertionError("accuracy path");
  route.update(1200);route.roll();route.roll();route.update(1900);
  if(route.getPath()!=2)throw new AssertionError("roll path");
  route.update(3000);
  if(route.getPath()!=2)throw new AssertionError("level hold");
  route.reset();route.update(1000);
  if(route.getPath()!=0)throw new AssertionError("reset");
  var root=Path.of(args[0]);
  var counts=new TreeMap<String,Integer>();
  var categories=new TreeMap<String,Integer>();
  int total=0,branches=0,forks=0,bars=0,empty=0;
  var paths=Files.walk(root,24).filter(Files::isRegularFile).toList();
  var cat=new Catalog(root.toFile(),paths.stream().map(Path::toFile).toList(),new ArrayList<>());
  for(var file:paths)if(file.toString().toLowerCase().endsWith(".tja")){
    total++;
    String k="ok";
    try{
      var s=Tja.INSTANCE.parse(Files.readAllBytes(file));
      var genre=CatalogKt.definition(file.toFile()).lines().map(String::trim)
          .filter(line->line.startsWith("GENRE:")).map(line->line.substring(6).trim()).findFirst().orElse("");
      categories.merge(cat.group(file.toFile(),genre).getName(),1,Integer::sum);
      for(var c:s.getCharts()){
        var b=c.getBranches();
        if(b!=null){
          branches++;forks+=b.getForks().size();
          var r=new Route(b,1);
          r.update(1e9);
          for(var n:b.getOther())r.active(n);
          for(var n:c.getNotes())r.active(n);
        }
        int m=0;
        for(var n:c.getNotes())if(n.getType()==-1)m++;
        if(m==0)empty++;
        bars+=m;
      }
      CatalogKt.audio(file.toFile(),s.getWave());
    }catch(Exception e){System.out.println(file.getFileName()+" "+e);k=e.getClass().getSimpleName();}
    counts.merge(k,1,Integer::sum);
  }
  System.out.println(total+" "+counts+" branched charts="+branches+" forks="+forks+" bars="+bars+" charts w/o bars="+empty);
  System.out.println(categories);
 }
}
