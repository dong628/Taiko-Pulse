package dev.taiko.app

data class Results(val score:Int,val good:Int,val ok:Int,val miss:Int,val best:Int,
                   val bonus:Int,val early:Int,val late:Int,val sum:Double,val soul:Int,val clearAt:Int,val histogram:IntArray){
    var sections:Performance?=null
    var timing=TimingWindows.DEFAULT
    var goodBins=IntArray(histogram.size)
    var endedEarly=false
    val accuracy get()=100.0*(good+ok*.5)/(good+ok+miss).coerceAtLeast(1)
    val rating get()=when{
        endedEarly || good+ok+miss==0 -> "–"
        accuracy==100.0 -> "SSS"
        accuracy>=98 -> "SS"
        accuracy>=95 -> "S"
        accuracy>=90 -> "A"
        accuracy>=80 -> "B"
        accuracy>=70 -> "C"
        else -> "D"
    }
    val average get()=sum/(good+ok).coerceAtLeast(1)
    val grade get()=when {
        endedEarly->ui("血量耗尽","Out of HP")
        soul<clearAt -> ui("未达标","Failed")
        miss+ok==0 -> ui("全良","All Perfect")
        miss==0 -> ui("全连击","Full Combo")
        else -> ui("通关","Clear")
    }
}

fun Chart.arrange(mode:Int,small:Boolean=false):Chart {
    if(mode==0 && !small)return this
    fun swap(notes:List<Note>)=notes.map{n->
        val t=if(small)when(n.type){3,4->n.type-2;6->5;else->n.type} else n.type
        if(t in 1..4 && (mode==1 || (mode==2 && kotlin.random.Random.nextBoolean())))
            n.copy(type=if(t%2==0)t-1 else t+1)
        else if(t!=n.type)n.copy(type=t) else n
    }
    return copy(notes=swap(notes),branches=branches?.copy(other=swap(branches.other)))
}

fun finishMark(scores:List<Results>):String?=when{
    scores.isEmpty() || scores.any{it.endedEarly || it.miss!=0 || it.good+it.ok==0}->null
    scores.all{it.ok==0}->"AP"
    else->"FC"
}
