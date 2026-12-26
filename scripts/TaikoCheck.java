import dev.taiko.app.*;
import java.nio.file.*;
class TaikoCheck {
 public static void main(String[] args)throws Exception{
 Song s=Tja.INSTANCE.parse(Files.readAllBytes(Path.of(args[0])));
 for(Chart c:s.getCharts()){
 int hits=0,rolls=0,bad=0;
 for(Note n:c.getNotes()) if(n.getType()>=5){rolls++;if(n.getEnd()<=n.getTime())bad++;}else if(n.getType()>0)hits++;
 if (bad>0 || hits==0) throw new AssertionError(c.getName());
 System.out.println(c.getName()+" "+hits+" rolls "+rolls+" invalid "+bad+" ms "+c.getDuration()+" last "+c.getNotes().stream().filter(n->n.getType()>0).mapToDouble(Note::getEnd).max());
 }
 }
}
