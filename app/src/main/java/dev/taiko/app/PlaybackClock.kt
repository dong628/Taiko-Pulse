package dev.taiko.app

/** Real-time milliseconds. Only a seek or restart may move the clock backwards. */
class PlaybackClock {
    private var anchor=0L
    private var position=0.0
    private var slope=1.0
    private var started=0L

    fun reset(now:Long,ms:Double){
        started=now;anchor=now;position=ms;slope=1.0
    }
    fun at(now:Long)=position+(now-anchor)*slope
    fun sync(now:Long,measured:Double){
        if(now<=anchor || now-started<250)return
        val predicted=at(now)
        // Slew small decoder delays over the next few frames instead of snapping on startup.
        val error=measured-predicted
        anchor=now;position=predicted
        // Ignore timestamp quantization and spread persistent drift over several beats.
        val correction=if(kotlin.math.abs(error)<.75)0.0 else (error/180.0).coerceIn(-.04,.04)
        slope=1.0+correction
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

// The calibration track places each click halfway through its beat.
fun fourthBeatDelta(time:Int,period:Int,previous:Int,elapsed:Long):Int?{
    val beat=time/period
    if(time<0 || beat%4!=3 || (beat==previous && elapsed<period*4))return null
    return (time%period-period/2).takeIf{kotlin.math.abs(it)<=260}
}
