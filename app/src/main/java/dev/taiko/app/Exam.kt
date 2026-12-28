package dev.taiko.app

import java.io.File
import org.json.JSONObject

data class Limit(val red:Int,val gold:Int)
data class Rule(val type:String,val limits:List<Limit>){
    val upper get()=type=="Good" || type=="Miss"
    val label get()=when(type){"Great"->ui("良","Great");"Good"->ui("可","OK");"Miss"->ui("不可","Miss");"Roll"->ui("连打","Roll");else->ui("击打","Hits")}
    fun value(r:Results)=value(r.good,r.ok,r.miss,r.bonus)
    fun value(good:Int,ok:Int,miss:Int,bonus:Int)=when(type){
        "Great"->good
        "Good"->ok
        "Miss"->miss
        "Roll"->bonus
        "HitCount"->good+ok+bonus
        else->error(type)
    }
    fun check(scores:List<Results>,gold:Boolean):Boolean{
        return limits.withIndex().all{(i,target)->
            val n=if(limits.size==1)scores.sumOf{value(it)} else value(scores[i])
            val bound=if(gold)target.gold else target.red
            if(upper)n<bound else n>=bound
        }
    }
    fun display(scores:List<Results>):String{
        val op=if(upper)"<" else "≥"
        val values=if(scores.isEmpty())"" else if(limits.size==1)scores.sumOf{value(it)}.toString()
            else scores.joinToString("/"){value(it).toString()}
        return "$label  $values  $op "+limits.joinToString("/"){it.red.toString()}+
            ui("    金 ","    Gold  ")+limits.joinToString("/"){it.gold.toString()}
    }
}
data class ExamSong(val entry:Entry,val course:String,val hidden:Boolean=false)
data class Exam(val title:String,val index:Int,val songs:List<ExamSong>,val gauge:Limit,val rules:List<Rule>){
    val recordKey get()="dan.$index.$title."+songs.joinToString { it.entry.file.path+it.course }+gauge+rules
    fun pass(scores:List<Results>,gold:Boolean)=scores.size==songs.size &&
        scores.last().soul>=(if(gold)gauge.gold else gauge.red) && rules.all{it.check(scores,gold)}
}
fun readExams(files:List<File>,entries:List<Entry>,errors:MutableList<String>):List<Exam>{
    val byPath=entries.associateBy{fileKey(it.file.path)}
    fun limit(obj:JSONObject)=Limit(obj.getInt("red"),obj.getInt("gold"))
    return files.mapNotNull{file->
        try{
            val json=JSONObject(file.definition())
            val tracks=json.getJSONArray("danSongs")
            require(tracks.length() in 1..20)
            val songs=List(tracks.length()){i->
                val o=tracks.getJSONObject(i)
                val path=File(file.parentFile!!,o.getString("path").replace('\\','/')).normalize()
                val e=byPath[fileKey(path.path)]?:error((if(english)"Missing ${path.name}" else "找不到 ${path.name}"))
                val c=courses[o.getInt("difficulty")]
                require(e.levels.any{it.course==c}){(if(english)"Missing difficulty in ${path.name}" else "${path.name} 缺少指定难度")}
                ExamSong(e,c,o.optBoolean("isHidden"))
            }
            val rules=json.getJSONArray("conditions")
            val conditions=List(rules.length()){i->
                val rule=rules.getJSONObject(i)
                val type=rule.getString("type")
                require(type in listOf("Good","Great","Roll","HitCount","Miss")){(if(english)"Unknown rule: $type" else "未知条件 $type")}
                val limits=rule.getJSONArray("threshold")
                require(limits.length()==1 || limits.length()==songs.size)
                Rule(type,List(limits.length()){j->limit(limits.getJSONObject(j))})
            }
            Exam(json.optString("title").ifBlank{file.parentFile!!.name.substringAfter('.')},
                json.getInt("danIndex"),songs,limit(json.getJSONObject("conditionGauge")),conditions)
        }catch(e:Exception){errors+="${file.parentFile?.name}/dan.json · ${e.message}";null}
    }.sortedBy{it.index}
}
