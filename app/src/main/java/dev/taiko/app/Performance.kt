package dev.taiko.app

// Tempo changes are in the original audio timeline, while the clipped note is in play time.
fun Note.rollTimes(course:String,rate:Double):List<Double>{
    val changes=tempos?:return emptyList()
    val multiplier=when(course){"简"->1;"普"->2;"难"->4;else->8}
    val result=ArrayList<Double>()
    val cap=if(target>0)minOf(target,10000) else 10000
    var phase=0.0
    for((i,change) in changes.withIndex()){
        val start=maxOf(time*rate,change.time)
        val stop=minOf(end*rate,changes.getOrNull(i+1)?.time?:Double.POSITIVE_INFINITY)
        if(start>=stop)continue
        val step=60000.0/change.bpm/multiplier
        val beats=(stop-start)/step
        while(result.size<cap && result.size<phase+beats-1e-8){
            result+=(start+(result.size-phase)*step)/rate
        }
        phase+=beats
    }
    return result
}

class Performance(val duration:Double){
    val bins=Array(120){IntArray(3)}
    fun mark(time:Double,judgement:Int){
        val index=(time*bins.size/duration).toInt().coerceIn(bins.indices)
        bins[index][judgement]++
    }
    fun clear()=bins.forEach{it.fill(0)}
}
