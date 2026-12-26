package dev.taiko.app

data class Fork(val at:Double,val decide:Double,val kind:String,val low:Double,val high:Double,
                val locks:Set<Int>)
data class Branches(val forks:List<Fork>,val sections:List<Double>,val other:List<Note>)

class Route(private val tree:Branches?,private val rate:Double){
    private val choices=IntArray(tree?.forks?.size?:0){-1}
    private var section=0
    private var next=0
    private var hits=0
    private var points=0
    private var taps=0
    private var locked=false
    var path=0
        private set
    fun reset(){
        choices.fill(-1);section=0;next=0;path=0;locked=false;clear()
    }
    private fun clear(){hits=0;points=0;taps=0}
    fun judge(value:Int){hits++;points+=value}
    fun roll(){taps++}
    fun update(time:Double){
        val b=tree?:return
        val ms=time*rate
        while(true){
            val sec=b.sections.getOrNull(section)?:Double.POSITIVE_INFINITY
            val fork=b.forks.getOrNull(next)
            val switch=fork?.decide?:Double.POSITIVE_INFINITY
            if(ms<minOf(sec,switch))return
            if(sec<switch){clear();section++;continue}
            if(fork==null)return
            val value=when(fork.kind){
                "r"->taps.toDouble()
                else->if(hits==0)0.0 else points*50.0/hits
            }
            if(!locked)path=when{value>=fork.high->2;value>=fork.low->1;else->0}
            choices[next++]=path
            if(path in fork.locks)locked=true
        }
    }
    fun active(n:Note):Boolean{
        if(n.fork<0)return true
        val route=choices[n.fork]
        return n.path==if(route<0)path else route
    }
}
