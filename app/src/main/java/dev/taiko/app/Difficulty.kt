package dev.taiko.app

val courses=listOf("简","普","难","鬼","裏")
data class Difficulty(val course:String,val stars:String){
    override fun toString()="★$stars"
    fun matches(rank:String?,level:String?)=(rank==null || rank==course) && (level==null || level==stars)
}
fun Chart.difficulty():Difficulty{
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
