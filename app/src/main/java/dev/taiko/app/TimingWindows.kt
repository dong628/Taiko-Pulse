package dev.taiko.app

import kotlin.math.abs

enum class TapGrade { GOOD, OK, MISS, OUTSIDE }

// Milliseconds of real time, independent of playback rate and scroll speed.
enum class TimingWindows(val goodMs:Double,val okMs:Double,val outerMs:Double){
    DEFAULT(50.0,100.0,100.0),
    STRICT(25.025,75.075,108.442);

    fun tap(deltaMs:Double):TapGrade{
        val distance=abs(deltaMs)
        return when{
            distance<=goodMs+EPSILON->TapGrade.GOOD
            distance<=okMs+EPSILON->TapGrade.OK
            distance<=outerMs+EPSILON->TapGrade.MISS
            else->TapGrade.OUTSIDE
        }
    }
    fun expired(deltaMs:Double)=deltaMs>outerMs+EPSILON
    companion object {
        const val KEY="mod.strict"
        private const val EPSILON=1e-7
    }
}
