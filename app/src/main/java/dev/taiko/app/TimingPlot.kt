package dev.taiko.app

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.max

class SectionBar(context:Context,private val performance:Performance):View(context){
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{isFakeBoldText=true}
    private val colors=intArrayOf(0xffffdc55.toInt(),0xff58e6ff.toInt(),0xffff5565.toInt())
    private val bins=performance.bins
    private val totals=IntArray(3){j->bins.sumOf{it[j]}}
    private val left get()=width*.178f
    private val cell get()=width*.665f/bins.size
    private var cursor=-1
    var reveal=1f
        set(value){field=value;invalidate()}
    private fun stamp(i:Int):String{
        val t=(performance.duration*i/bins.size/100).toInt()
        return "%d:%02d.%d".format(t/600,t/10%60,t%10)
    }
    override fun onTouchEvent(e:android.view.MotionEvent):Boolean{
        cursor=if(e.x in left..left+cell*bins.size)((e.x-left)/cell).toInt().coerceIn(bins.indices) else -1
        invalidate()
        return true
    }
    override fun onDraw(canvas:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        val pitch=minOf(cell,h*.11f)
        val bottom=(h+8*pitch)*.5f
        val gap=max(1f,pitch*.13f)
        ink.color=0xff171228.toInt()
        canvas.drawRoundRect(0f,0f,w,h,h*.23f,h*.23f,ink)
        for((i,bin) in bins.withIndex()){
            val x=left+cell*i
            val wave=((reveal*1.22f-i.toFloat()/bins.size)*5f).coerceIn(0f,1f)
            val count=(bin.sum().coerceAtMost(8)*wave+.5f).toInt()
            // A single mistake remains visible even in a dense passage.
            val color=colors[when{bin[2]>0->2;bin[1]>0->1;else->0}]
            for(j in 0..7){
                val y=bottom-pitch*j
                ink.color=if(j<count)color else 0xff2b2540.toInt()
                canvas.drawRect(x,y-pitch+gap,x+cell-gap,y,ink)
            }
        }
        if(cursor>=0){
            ink.color=Color.WHITE;ink.style=Paint.Style.STROKE;ink.strokeWidth=gap
            val x=left+cell*cursor
            canvas.drawRect(x-gap,bottom-8*pitch,x+cell,bottom+gap,ink)
            ink.style=Paint.Style.FILL
        }
        val counts=bins.getOrNull(cursor)?:totals
        val total=counts.sum()
        val unit=minOf(h*.28f,w*.017f)
        ink.textAlign=Paint.Align.CENTER
        ink.color=Color.WHITE
        ink.textSize=if(cursor<0)unit*1.12f else unit*.82f
        canvas.drawText(if(cursor<0)"分段表现" else "${stamp(cursor)} – ${stamp(cursor+1)}",left*.5f,h*.42f,ink)
        ink.textSize=unit*.9f
        for(i in counts.indices){
            ink.color=colors[i]
            canvas.drawText(counts[i].toString(),left*(.2f+i*.3f),h*.81f,ink)
        }
        ink.textSize=unit
        for(i in 0..1){
            val y=h*(.41f+i*.40f)
            val value=if(i==0)counts[0].toDouble() else counts[0]+.5*counts[1]
            ink.textAlign=Paint.Align.LEFT;ink.color=0xffc8c1db.toInt()
            canvas.drawText(if(i==0)"良率" else "精度",w*.857f,y,ink)
            ink.textAlign=Paint.Align.RIGHT;ink.color=Color.WHITE
            canvas.drawText(if(total==0)"—" else "%.1f%%".format(100*value/total),w*.983f,y,ink)
        }
    }
}
