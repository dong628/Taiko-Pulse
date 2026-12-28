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

// The clip boundaries use source milliseconds, but the count-in uses wall time.
class PracticeLead(start:Double,rate:Double){
    val origin=(start-3000.0*rate).coerceAtLeast(0.0)
    val silence=Math.round((3000.0-(start-origin)/rate).coerceAtLeast(0.0))
}
