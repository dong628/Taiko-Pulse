package dev.taiko.app

/** Limits follow actual judgements. Practice rewinds reset the same counters. */
class LifeChallenge(ok:Int,miss:Int){
    companion object {
        val presets=listOf(0,1,5,10,50,100)
        const val OK_KEY="mod.okLife"
        const val MISS_KEY="mod.missLife"
        fun limit(value:Int)=if(value in presets)value else 0
    }
    val okLimit=limit(ok)
    val missLimit=limit(miss)
    val enabled=okLimit>0 || missLimit>0
    fun shouldStop(action:LifeAction,okCount:Int,missCount:Int)=
        action!=LifeAction.CONTINUE && exhausted(okCount,missCount)
    fun exhausted(okCount:Int,missCount:Int)=
        (okLimit>0 && okCount>=okLimit) || (missLimit>0 && missCount>=missLimit)
}

enum class LifeAction(val icon:String){
    RETRY("自动重开"),END("自动结束"),CONTINUE("继续游戏");
    companion object{
        const val KEY="mod.lifeAction"
        fun from(index:Int)=entries.getOrNull(index)?:RETRY
    }
}
