package dev.taiko.app

val courses=listOf("简","普","难","鬼","裏")
data class Difficulty(val course:String,val stars:String){
    override fun toString()="★$stars"
    fun matches(rank:String?,level:String?)=(rank==null || rank==course) && (level==null || level==stars)
}
fun Chart.difficulty()=difficultyOf(name,level)
fun difficultyOf(name:String,level:String):Difficulty{
    val course=when(name.trim().lowercase()){
        "0","easy","かんたん"->"简"
        "1","normal","ふつう"->"普"
        "2","hard","むずかしい"->"难"
        "3","oni","おに"->"鬼"
        "4","edit","ura","裏"->"裏"
        else->name
    }
    return Difficulty(course,level.trim().removeSuffix(".0"))
}

val courseColors=listOf(0xff108f83.toInt(),0xff247acc.toInt(),0xffdf6626.toInt(),coral,plum)
fun courseColor(c:String)=courseColors[courses.indexOf(c).coerceAtLeast(0)]

// v1 saves the original TJA COURSE and LEVEL, while the shelf caches normalized values.
class BestScores(records:Map<String,*>) {
    private val scores=mutableMapOf<String,MutableMap<Difficulty,Int>>()
    init {
        for((key,value) in records){
            if(value !is Int || value<=0 || !key.startsWith("ac16.") || key.endsWith(".combo"))continue
            val suffix=key.removePrefix("ac16.")
            val raw=if(suffix.endsWith(".0") && suffix.substringBeforeLast('.').substringAfterLast('.').toIntOrNull()!=null) suffix.dropLast(2) else suffix
            val pathCourse=raw.substringBeforeLast('.')
            val d=difficultyOf(pathCourse.substringAfterLast('.'),raw.substringAfterLast('.'))
            val byLevel=scores.getOrPut(pathCourse.substringBeforeLast('.')){mutableMapOf()}
            byLevel[d]=maxOf(byLevel[d]?:0,value)
        }
    }
    fun get(id:String,d:Difficulty?)=d?.let{scores[id]?.get(it)}
}
