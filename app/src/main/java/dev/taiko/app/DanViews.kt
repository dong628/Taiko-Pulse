package dev.taiko.app

import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.*

private const val amber=0xffffce52.toInt()
private const val mint=0xff51ebcf.toInt()

class ExamBars(plan:Exam,previous:List<Results>){
    val position="${previous.size+1} / ${plan.songs.size}"
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{isFakeBoldText=true}
    private class Meter(val rule:Rule,previous:List<Results>){
        val total=rule.limits.size==1
        val limit=rule.limits[if(total)0 else previous.size]
        val base=if(total)previous.sumOf{rule.value(it)} else 0
        val target=targetLabel(listOf(limit.red),rule.upper)+ui("  金 ","  G ")+
            targetLabel(listOf(limit.gold),rule.upper)
        val name=(if(total)ui("总 ","All  ") else ui("本曲 ","Song  "))+rule.label
        var last=-1
        var digits=""
    }
    private val meters=plan.rules.map{Meter(it,previous)}
    fun draw(c:Canvas,w:Float,h:Float,good:Int,ok:Int,miss:Int,bonus:Int){
        if(meters.isEmpty())return
        val pitch=w*.94f/meters.size
        val y=h*.465f
        val r=h*.018f
        for(i in meters.indices){
            val m=meters[i]
            val n=m.base+m.rule.value(good,ok,miss,bonus)
            if(n!=m.last){m.last=n;m.digits=n.toString()}
            val hi=m.rule.upper
            val red=m.limit.red
            val gold=m.limit.gold
            val tint=when{
                if(hi)n<gold else n>=gold->amber
                if(hi)n<red else n>=red->mint
                hi->coral
                else->0xff81caff.toInt()
            }
            val x=w*.03f+pitch*i
            val end=x+pitch-w*.009f
            ink.color=0xf2241c48.toInt()
            c.drawRoundRect(x,y,end,y+h*.106f,r,r,ink)
            val left=x+r
            val right=end-r
            ink.textSize=min(h*.036f,pitch*(if(english).045f else .052f))
            ink.textAlign=Paint.Align.LEFT
            ink.color=Color.WHITE
            c.drawText(m.name,left,y+h*.046f,ink)
            ink.textAlign=Paint.Align.CENTER
            ink.color=tint
            c.drawText(m.digits,x+pitch*.31f,y+h*.046f,ink)
            ink.textAlign=Paint.Align.RIGHT
            ink.textSize*=.92f
            ink.textSize*=min(1f,pitch*.54f/ink.measureText(m.target).coerceAtLeast(1f))
            ink.color=amber
            c.drawText(m.target,right,y+h*.046f,ink)
            val top=y+h*.065f
            ink.color=0xff594975.toInt()
            c.drawRoundRect(left,top,right,top+r,r/2,r/2,ink)
            val size=max(1,if(hi)red else gold)
            val fraction=((if(hi)red-n else n).toFloat()/size).coerceIn(0f,1f)
            ink.color=tint
            c.drawRoundRect(left,top,left+(right-left)*fraction,top+r,r/2,r/2,ink)
            val tick=left+(right-left)*(if(hi)red-gold else red)/size
            ink.color=Color.WHITE
            c.drawRect(tick-2,top-3,tick+2,top+r+3,ink)
        }
    }
}

/** A foreground-only clock prevents a song starting under the lock screen. */
class Interlude(host:MainActivity,val mark:String?,val subtitle:String,val title:String,
                private val done:()->Unit):View(host){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        textAlign=Paint.Align.CENTER;typeface=Typeface.DEFAULT_BOLD
    }
    private val animated=host.motion()
    private val duration=if(mark==null)5000L else 1900L
    private var elapsed=0L
    private var last=SystemClock.uptimeMillis()
    private var running=true
    private var pending=false
    fun pauseClock(){running=false}
    fun resumeClock(){last=SystemClock.uptimeMillis();running=true;invalidate()}
    override fun onDraw(c:Canvas){
        if(!running)return
        val now=SystemClock.uptimeMillis()
        elapsed+=now-last;last=now
        val t=(elapsed.toFloat()/duration).coerceIn(0f,1f)
        val w=width.toFloat();val h=height.toFloat()
        val accent=when(mark){"AP"->amber;"FC"->mint;else->0xffa893ff.toInt()}
        c.drawColor(0xff191339.toInt())
        val intro=if(animated)min(1f,elapsed/370f) else 1f
        c.save()
        c.translate(w*.5f,h*.46f)
        if(animated){
            c.save()
            c.rotate(t*28)
            for(i in 0..39){
                paint.color=if(i%2==0)0x337451df else 0x22463091
                c.drawRect(0f,-h*.024f,w,h*.024f,paint)
                c.rotate(9f)
            }
            c.restore()
            for(i in 0..81){
                val phase=(t*1.4f+i*.371f)%1f
                val a=i*2.4f
                paint.color=when(i%3){0->accent;1->coral;else->Color.WHITE}
                paint.alpha=((1f-phase)*240).toInt()
                val x=cos(a)*phase*w*.7f
                val y=sin(a)*phase*h*.87f
                c.drawRect(x,y,x+h*.018f,y+h*.013f,paint)
            }
        }
        fun label(s:String,y:Float,size:Float,color:Int){
            paint.color=color;paint.textSize=h*size
            paint.textSize*=min(1f,w*.86f/paint.measureText(s).coerceAtLeast(1f))
            c.drawText(s,0f,h*y,paint)
        }
        val zoom=1f-(1-intro).pow(3)+.12f*sin(intro*PI.toFloat())
        c.scale(zoom,zoom)
        paint.color=accent
        paint.style=Paint.Style.STROKE;paint.strokeWidth=h*.009f
        c.drawCircle(0f,0f,h*.265f,paint)
        c.drawArc(-h*.29f,-h*.29f,h*.29f,h*.29f,-90f,360f*(1-t),false,paint)
        paint.style=Paint.Style.FILL
        paint.color=plum;c.drawCircle(0f,0f,h*.25f,paint)
        label(subtitle,-.345f,.055f,Color.WHITE)
        label(mark?:((duration-elapsed).coerceAtLeast(1)/1000.0).let{ceil(it).toInt().toString()},.083f,.25f,accent)
        label(title,.415f,.076f,Color.WHITE)
        c.restore()
        if(t>=1f){
            if(!pending){
                pending=true
                post{pending=false;if(isAttachedToWindow && running)done()}
            }
        }else postInvalidateOnAnimation()
    }
}
