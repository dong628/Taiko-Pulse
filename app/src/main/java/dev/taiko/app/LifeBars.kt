package dev.taiko.app

import android.graphics.*
import kotlin.math.roundToInt

internal class LifeBars(limits:LifeChallenge){
    private class Bar(val name:String,val label:String,val limit:Int,val color:Int){
        var icon:Bitmap?=null
        var used=0
        var counter="$limit / $limit"
        var changedAt=-1000L
    }
    private val bars=buildList{
        if(limits.okLimit>0)add(Bar("可血条",ui("可","OK"),limits.okLimit,0xff61dcff.toInt()))
        if(limits.missLimit>0)add(Bar("不可血条",ui("不可","Miss"),limits.missLimit,0xffff7089.toInt()))
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=Typeface.DEFAULT_BOLD}
    fun resize(h:Int){
        val size=(h*.062f).roundToInt().coerceAtLeast(1)
        for(bar in bars){
            bar.icon=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888).also{
                Mark(bar.name,Color.WHITE).apply{setBounds(0,0,size,size);draw(Canvas(it))}
            }
        }
    }
    fun draw(c:Canvas,w:Float,h:Float,ok:Int,miss:Int,now:Long){
        val pitch=w*.94f/bars.size
        val y=h*.465f
        val r=h*.018f
        for(i in bars.indices){
            val bar=bars[i]
            val used=minOf(bar.limit,if(bar.name=="可血条")ok else miss)
            if(bar.used!=used){
                bar.changedAt=if(used>bar.used)now else -1000L
                bar.used=used
                bar.counter="${(bar.limit-used).coerceAtLeast(0)} / ${bar.limit}"
            }
            val x=w*.03f+pitch*i
            val end=x+pitch-w*.009f
            val flash=(1f-(now-bar.changedAt)/210f).coerceIn(0f,1f)
            paint.color=0xf2241c48.toInt()
            c.drawRoundRect(x,y,end,y+h*.106f,r,r,paint)
            bar.icon?.let{c.drawBitmap(it,x+r,y,null)}
            paint.color=bar.color;paint.textSize=h*.038f;paint.textAlign=Paint.Align.LEFT
            c.drawText(bar.label,x+r+h*.072f,y+h*.047f,paint)
            paint.color=Color.WHITE;paint.textAlign=Paint.Align.RIGHT
            c.drawText(bar.counter,end-r,y+h*.047f,paint)
            val left=x+r;val right=end-r;val top=y+h*.066f
            val unit=(right-left)/bar.limit
            paint.color=0xff534572.toInt()
            c.drawRoundRect(left,top,right,top+r,r/2,r/2,paint)
            val stop=left+(bar.limit-used).coerceAtLeast(0)*unit
            paint.color=bar.color
            if(stop>left)c.drawRoundRect(left,top,stop,top+r,r/2,r/2,paint)
            if(flash>0f){
                paint.color=Color.WHITE;paint.alpha=(flash*230).toInt()
                c.drawRect(stop,top,minOf(right,stop+unit),top+r,paint)
                paint.color=bar.color;paint.alpha=(flash*90).toInt()
                c.drawRoundRect(x,y,end,y+h*.106f,r,r,paint)
            }
            if(bar.limit<=10){
                paint.color=0xff241c48.toInt()
                for(j in 1 until bar.limit)c.drawRect(left+unit*j-1,top,left+unit*j+1,top+r,paint)
            }
        }
    }
}
