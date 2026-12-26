package dev.taiko.app

import android.graphics.*
import android.os.SystemClock
import kotlin.math.*

// Fixed-size trail storage keeps simultaneous touches independent on high-refresh screens.
class StageEffects{
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        typeface=Typeface.create("sans-serif-black",Typeface.NORMAL)
        textAlign=Paint.Align.CENTER
    }
    private val at=LongArray(12)
    private val x=FloatArray(at.size)
    private val y=FloatArray(at.size)
    private val tint=IntArray(at.size)
    private var cursor=0
    private val born=SystemClock.uptimeMillis()
    private var celebration=0L
    private var message=""
    private val gold=0xffffd357.toInt()
    private val ice=0xff8affff.toInt()
    private var full=false
    private var gaugePulse=0L
    fun contact(px:Float,py:Float,inner:Boolean,now:Long){
        at[cursor]=now;x[cursor]=px;y[cursor]=py
        tint[cursor]=if(inner)gold else ice
        cursor=(cursor+1)%at.size
    }
    fun combo(value:Int){
        if(value!=50 && value%100!=0)return
        message="$value  COMBO"
        celebration=SystemClock.uptimeMillis()
    }
    fun draw(c:Canvas,now:Long,soul:Int){
        val w=c.width.toFloat();val h=c.height.toFloat()
        if(soul==100 && !full)gaugePulse=now
        full=soul==100
        val glow=(now-gaugePulse)/680f
        if(glow in 0f..1f){
            ink.color=gold;ink.alpha=(205*(1-glow)).toInt()
            val center=w*(.46f+.32f*glow)
            for(k in 0..9){
                val d=h*(.008f+.004f*(k%3))
                val px=center-h*.016f*k
                val py=h*(.056f+sin(glow*PI.toFloat())*(k%5-2)*.024f)
                c.save();c.rotate(45f,px,py);c.drawRect(px-d,py-d,px+d,py+d,ink);c.restore()
            }
        }
        c.save();c.clipRect(0f,h*.44f,w,h)
        for(i in at.indices){
            val t=(now-at[i])/270f
            if(t !in 0f..1f)continue
            val size=h*(.035f+.102f*(2-t)*t)
            ink.style=Paint.Style.STROKE;ink.strokeWidth=h*(.002f+.011f*(1-t))
            ink.color=tint[i];ink.alpha=(225*(1-t)).toInt()
            c.drawCircle(x[i],y[i],size,ink)
            ink.style=Paint.Style.FILL;ink.alpha=(63*(1-t)).toInt()
            c.drawCircle(x[i],y[i],size*.79f,ink)
            ink.color=Color.WHITE;ink.alpha=(255*(1-t)).toInt()
            c.save();c.translate(x[i],y[i]);c.rotate(i*17f+t*36)
            for(k in 0..5){
                c.drawRoundRect(size*1.14f,-h*.0045f,size*1.14f+h*.039f*(1-t),h*.0045f,3f,3f,ink)
                c.rotate(60f)
            }
            c.restore()
        }
        val t=(now-celebration)/860f
        if(t in 0f..1f && message.isNotEmpty()){
            val fade=min(1f,(1-t)*3)
            c.save();c.translate(w*.5f,h*(.645f-.08f*t))
            val scale=1f+.24f*sin(min(t*5f,1f)*PI).toFloat()
            c.scale(scale,scale)
            ink.textSize=h*.068f;ink.strokeJoin=Paint.Join.ROUND;ink.strokeWidth=h*.012f
            ink.style=Paint.Style.STROKE;ink.color=plum;ink.alpha=(fade*255).toInt()
            c.drawText(message,0f,0f,ink)
            ink.style=Paint.Style.FILL;ink.color=gold;ink.alpha=(fade*255).toInt()
            c.drawText(message,0f,0f,ink)
            for(i in 0..19){
                val px=(if(i%2==0)1 else -1)*h*(.22f+t*(.26f+i%7*.08f))
                val py=h*(t*t*.63f-t*(.22f+.13f*(i%5)))
                ink.color=if(i%3==0)Color.WHITE else gold;ink.alpha=(fade*218).toInt()
                c.save();c.translate(px,py);c.rotate(500*t+i*29f)
                c.drawRect(-h*.007f,-h*.015f,h*.007f,h*.015f,ink);c.restore()
            }
            c.restore()
        }
        c.restore()
        val intro=(now-born)/480f
        if(intro in 0f..1f){
            val travel=(1-intro)*(1-intro)*(1-intro)
            for(i in 0..1){
                c.save()
                if(i==1){c.translate(w,h);c.rotate(180f)}
                c.skew(-.18f,0f)
                val edge=travel*(w*.5f+h*.09f)
                ink.color=gold;c.drawRect(-h,0f,edge+h*.03f,h,ink)
                ink.color=coral;c.drawRect(-h,0f,edge,h,ink)
                ink.color=plum;c.drawRect(-h,0f,edge-h*.065f,h,ink)
                c.restore()
            }
        }
    }
}
