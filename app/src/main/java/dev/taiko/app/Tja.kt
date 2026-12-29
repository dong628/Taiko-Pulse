package dev.taiko.app

data class Tempo(val time:Double,val bpm:Double)
data class Note @JvmOverloads constructor(val time:Double,val type:Int,val speed:Double,val fever:Boolean,
                var end:Double=time,val target:Int=0,val fork:Int=-1,val path:Int=0,
                val tempos:MutableList<Tempo>?=null)
data class Chart @JvmOverloads constructor(val name:String,val level:String,val notes:List<Note>,val duration:Double,val branches:Branches?=null,val measures:List<Double> = emptyList(),
    val baseBpm:Double=120.0){
    fun scrollSpeed(note:Note,uniform:Boolean)=if(uniform)baseBpm/240000.0 else note.speed
}
data class Song(val title:String,val wave:String,val charts:List<Chart>,val demoMs:Long=0)

object Tja {
    fun parse(bytes:ByteArray):Song {
        val utf=bytes.toString(Charsets.UTF_8)
        val text=if ('�' in utf) bytes.toString(charset("Shift_JIS")) else utf
        val fields=mutableMapOf<String,String>()
        val charts=mutableListOf<Chart>()
        var body:MutableList<String>?=null
        var player=""
        for(raw in text.removePrefix("\uFEFF").lineSequence()){
            val line=raw.substringBefore("//").trim().removeSuffix("\u0081@").trim()
            if(line.startsWith("#LYRIC"))continue
            when {
                line.isEmpty()->continue
                line.startsWith("#START")->{player=line.removePrefix("#START").trim();body=mutableListOf()}
                line=="#END"->{
                    val name=fields["COURSE"]?:"Oni"
                    if(player!="P2" && (player!="P1" || charts.none{it.name==name}))
                        charts+=decode(fields,requireNotNull(body))
                    body=null
                    fields.keys.removeAll{it.startsWith("BALLOON")}
                }
                body!=null->body.add(line)
                ':' in line->fields[line.substringBefore(':').trim().uppercase()]=line.substringAfter(':').trim()
            }
        }
        require(body==null && charts.isNotEmpty()){ui("谱面缺少 START 或 END","Missing START or END")}
        return Song(fields["TITLE"]?:ui("未命名","Untitled"),fields["WAVE"].orEmpty(),charts, ((fields["DEMOSTART"]?.toDoubleOrNull()?:0.0)*1000).toLong().coerceAtLeast(0))
    }

    private fun decode(f:Map<String,String>,lines:List<String>):Chart {
        if(lines.none{it.startsWith("#BRANCHSTART")})return linear(f,lines)
        val paths=List(3){mutableListOf<String>()}
        val locks=mutableListOf<MutableSet<Int>>()
        val targets=mutableListOf<Triple<String,Double,Double>>()
        var lane=-1
        var open=false
        var seen=mutableSetOf<Int>()
        var start=0
        fun broadcast(s:String)=paths.forEach{it+=s}
        fun close(){
            if(!open)return
            // Some charts end with just #N. Reuse that lane for missing alternatives.
            if(0 in seen)for(i in 1..2)if(i !in seen)paths[i].addAll(paths[0].drop(start))
            broadcast("#JOIN")
            open=false;lane=-1
        }
        for(l in lines)when{
            l.startsWith("#BRANCHSTART")->{
                close()
                val args=l.removePrefix("#BRANCHSTART").lowercase().split(',').map{it.trim()}
                require(args.size>=3 && args[0] in listOf("p","r")){ui("分支条件无效","Invalid branch condition")}
                targets+=Triple(args[0],args[1].toDouble(),args[2].toDouble())
                locks.add(mutableSetOf())
                broadcast("#FORK")
                open=true;seen=mutableSetOf();start=paths[0].size
            }
            l=="#BRANCHEND"->close()
            l in listOf("#N","#E","#M") && open->{
                lane=listOf("#N","#E","#M").indexOf(l);seen+=lane
            }
            l=="#LEVELHOLD" && locks.isNotEmpty()->if(lane>=0)locks.last().add(lane) else locks.last().addAll(listOf(0,1,2))
            l=="#SECTION" && lane==2->broadcast(l)
            lane<0->broadcast(l)
            else->paths[lane]+=l
        }
        close()
        val times=mutableListOf<Pair<Double,Double>>()
        val sections=mutableListOf<Double>()
        val base=linear(f,paths[0],0,times,sections)
        val extra=(1..2).flatMap{i->linear(f,paths[i],i).notes.filter{it.fork>=0}}
        val forks=times.mapIndexed{i,(at,decision)->
            val (kind,low,high)=targets[i]
            Fork(at,decision,kind,low,high,locks[i])
        }
        return base.copy(branches=Branches(forks,sections,extra))
    }

    private fun linear(f:Map<String,String>,lines:List<String>,path:Int=0,
                       times:MutableList<Pair<Double,Double>> = mutableListOf(),
                       sections:MutableList<Double> = mutableListOf()):Chart {
        var fork=-1
        var previous=Double.NEGATIVE_INFINITY
        val baseBpm=f.getValue("BPM").toDouble()
        require(baseBpm.isFinite() && baseBpm>0)
        var bpm=baseBpm
        var time=-(f["OFFSET"]?.toDoubleOrNull()?:0.0)*1000
        var scroll=1.0
        var measure=1.0
        var fever=false
        var bars=true
        var roll:Note?=null
        val balloons=(f[listOf("BALLOONNOR","BALLOONEXP","BALLOONMAS")[path]]?:f["BALLOON"]).orEmpty().split(',').mapNotNull{it.trim().toIntOrNull()}.iterator()
        val notes=mutableListOf<Note>()
        val measures=mutableListOf<Double>()
        val pending=mutableListOf<String>()
        fun flush(){
            val count=pending.filterNot{it.startsWith('#')}.sumOf{it.length}.coerceAtLeast(1)
            var first=true
            for(token in pending){
                if(token.startsWith('#')){
                    val arg=token.dropWhile{!it.isWhitespace()}.trim()
                    when(val cmd=token.takeWhile{!it.isWhitespace()}){
                        "#BPMCHANGE"->{
                            bpm=arg.toDouble()
                            require(bpm.isFinite() && bpm>0)
                            roll?.tempos?.add(Tempo(time,bpm))
                        }
                        "#SCROLL","#SCROL"->scroll=arg.toDouble()
                        "#DELAY"->time+=arg.toDouble()*1000
                        "#MEASURE"->measure=arg.substringBefore('/').toDouble()/arg.substringAfter('/').toDouble()
                        "#GOGOSTART"->fever=true
                        "#GOGOEND"->fever=false
                        "#BARLINEON"->bars=true
                        "#BARLINEOFF"->bars=false
                        "#FORK"->{
                            fork=times.size
                            val decision=maxOf(previous,time-minOf(1000.0,240000*measure/bpm))
                            times+=time to decision;previous=time
                        }
                        "#JOIN"->fork=-1
                        "#SECTION"->sections+=time
                        "#LEVELHOLD"->Unit
                        else->error((if(english)"Unsupported: $cmd" else "暂不支持 $cmd"))
                    }
                    continue
                }
                require(bpm>0 && measure>0 && (time+bpm+measure+scroll).isFinite())
                val speed=bpm*scroll/240000
                if(first)measures+=time
                if(first && bars) notes+=Note(time,-1,speed,fever,fork=fork,path=path)
                first=false
                for(c in token){
                    val k=c.digitToInt()
                    when(k){
                        0->Unit
                        8->{roll?.end=time;roll=null}
                        else->{
                            val target=if(k==7||k==9) (if(balloons.hasNext()) balloons.next() else 5) else 0
                            val n=Note(time,k,speed,fever,target=target,fork=fork,path=path,
                                tempos=if(k>=5)mutableListOf(Tempo(time,bpm)) else null)
                            if(k>=5) roll=n
                            notes+=n
                        }
                    }
                    time+=240000*measure/bpm/count
                }
            }
            pending.clear()
        }
        for(line in lines){
            if(line.startsWith('#')) pending+=line
            else {
                var buf=""
                for(c in line) when {
                    c==','->{
                        if(buf.isNotEmpty()) pending+=buf
                        if(pending.none{!it.startsWith('#')}) pending+="0"
                        flush()
                        buf=""
                    }
                    !c.isWhitespace()->buf+=c
                }
                if(buf.isNotEmpty()) pending+=buf
            }
        }
        if(pending.isNotEmpty())flush()
        require(pending.all{it.startsWith('#')} && notes.any{it.type>0} && time.isFinite()){ui("谱面不完整","Incomplete chart")}
        return Chart(f["COURSE"]?:"Oni",f["LEVEL"]?:"?",notes,time,measures=measures,baseBpm=baseBpm)
    }
}
