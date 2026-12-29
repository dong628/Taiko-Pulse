package dev.taiko.app

/** Real-time milliseconds. Only a seek or restart may move the clock backwards. */
class PlaybackClock {
    private var anchor=0L
    private var position=0.0
    private var slope=1.0
    var locked=false
        private set
    private var requested=0L
    private var lastMedia=0.0

    // start() only queues work on the music looper. Do not let that queue or
    // decoder warm-up advance the chart before the first advancing sample.
    fun prime(now:Long,origin:Double){
        requested=now;anchor=now;position=origin;lastMedia=origin
        slope=0.0;locked=false
    }
    fun at(now:Long)=position+(now-anchor)*slope
    fun sync(stamp:Long,measured:Double,now:Long){
        if(stamp<requested || now<anchor || now<stamp || measured<=lastMedia)return
        // Reject stale positions after seeking. All values here are real ms.
        if(!locked){
            if(measured-position<1.0)return
            val age=stamp-requested
            if(age<500 && measured-position>age+50)return
            // Some codecs expose an initial packet timestamp before output starts.
            // Don't lock to a non-zero position already present at the start call.
            if(age<4){lastMedia=measured;return}
            locked=true
            anchor=now;position=measured+(now-stamp);slope=1.0
        }else{
            val predicted=at(now)
            val error=measured+(now-stamp)-predicted
            anchor=now;position=predicted
            slope=1.0+if(kotlin.math.abs(error)<.75)0.0 else (error/140.0).coerceIn(-.04,.04)
        }
        lastMedia=measured
    }
}

// All times except the countdown and silence are on the source timeline.
class PracticeLead(start:Double,rate:Double,notes:List<Note>,scroll:Double,displayOffsetMs:Int){
    // Invert Stage's projection. Allow for a large note's radius beyond the right edge.
    // Later notes can enter first after a SCROLL or BPM change.
    val entry=notes.fold(start){earliest,n->
        val velocity=n.speed*scroll
        if(velocity<=0.0)earliest else minOf(earliest,
            n.time+displayOffsetMs*rate-(1.0-LINE+MARGIN)/velocity)
    }
    val origin=(entry-3000.0*rate).coerceAtLeast(0.0)
    val silence=Math.round((origin-entry)/rate+3000.0).coerceAtLeast(0L)

    companion object {
        const val LINE=.17
        private const val MARGIN=.046
    }
}

class PauseTaps {
    private var first=-1000L
    fun armed(now:Long)=now-first in 0..450
    fun clear(){first=-1000L}
    fun tap(now:Long):Boolean{
        if(armed(now)){clear();return true}
        first=now
        return false
    }
}

// Visual transitions start at the transient, not at the start of its PCM block.
fun clickBeat(time:Int,period:Int)=Math.floorDiv(time-period/2,period)
fun clickTime(beat:Int,period:Int)=beat*period+period/2
fun calibratedJudge(median:Int,offset:Int)=(median-offset).coerceIn(-500,500)

fun fourthBeatDelta(time:Int,period:Int,previous:Int,elapsed:Long):Int?{
    val beat=time/period
    if(time<0 || beat%4!=3 || (beat==previous && elapsed<period*4))return null
    return (time-clickTime(beat,period)).takeIf{kotlin.math.abs(it)<=260}
}
