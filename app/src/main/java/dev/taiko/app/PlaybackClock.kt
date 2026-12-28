package dev.taiko.app

/** Real-time milliseconds. Only a seek or restart may move the clock backwards. */
class PlaybackClock {
    private var anchor=0L
    private var position=0.0
    private var slope=1.0

    fun reset(now:Long,ms:Double){
        anchor=now;position=ms;slope=1.0
    }
    fun at(now:Long)=position+(now-anchor)*slope
    fun sync(now:Long,measured:Double){
        if(now<=anchor)return
        val predicted=at(now)
        // Slew small decoder delays over the next few frames instead of snapping on startup.
        val error=measured-predicted
        reset(now,predicted)
        slope=1.0+(error/160.0).coerceIn(-.12,.12)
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
