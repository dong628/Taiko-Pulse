package dev.taiko.app

import android.graphics.*
import android.media.MediaPlayer
import android.os.SystemClock
import android.view.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

// The click is centered inside each beat. Sample the fourth beat of four bars.
class Calibration(private val host:MainActivity, private val changed:()->Unit):View(host){
    private val period=600
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;isFakeBoldText=true}
    private val player=MediaPlayer()
    private val clock=PlaybackClock()
    private var lastPosition=0
    private var sampledAt=-100L
    private fun sampleClock():Int{
        val before=SystemClock.uptimeMillis()
        if(active && before-sampledAt>=12){
            val position=player.currentPosition
            val now=SystemClock.uptimeMillis()
            val stamp=before+(now-before)/2
            if(position<lastPosition-period){
                clock.prime(stamp,0.0)
                lastBeat=-1
            }
            clock.sync(stamp,position.toDouble(),now)
            lastPosition=position
            sampledAt=now
        }
        return clock.at(SystemClock.uptimeMillis()).roundToInt()
    }
    private val audio=mutableListOf<Int>()
    private fun targetRadius()=minOf(height*.216f,width*.22f)
    private var lastBeat=-1
    private var lastTap=0L
    private var active=false
    private var closed=false
    val complete get()=audio.size==4
    private val offset=host.opt("offset")
    val judgement get()=calibratedJudge(median(audio),offset)
    private fun median(list:List<Int>):Int{
        if(list.isEmpty())return 0
        val sorted=list.sorted()
        return ((sorted[(sorted.size-1)/2]+sorted[sorted.size/2])/2.0).roundToInt()
    }
    private fun spread(list:List<Int>):Int{
        val center=median(list)
        return median(list.map{abs(it-center)})
    }
    val stable get()=complete && spread(audio)<=45

    init{
        val file=File(host.cacheDir,"calibration-600-accent.wav")
        // Avoid a codec loop boundary during the normal four-tap measurement.
        val beats=80
        val length=48000*period/1000
        val bytes=length*beats*2
        if(file.length()!=bytes+44L){
            val out=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            out.put("RIFF".toByteArray()).putInt(bytes+36).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(1).putInt(48000).putInt(96000).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(bytes)
            val regular=calibrationClick(period,false)
            val accent=calibrationClick(period,true)
            file.outputStream().use{stream->
                stream.write(out.array(),0,44)
                repeat(beats){beat->stream.write(if(beat%4==3)accent else regular)}
            }
        }
        player.setDataSource(file.path);player.isLooping=true;player.prepare()
        player.setVolume(.72f,.72f)
        contentDescription=ui("第四拍点击中央","Tap the center on beat four")
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();start()}
    override fun onDetachedFromWindow(){close();super.onDetachedFromWindow()}
    fun start(){
        if(closed || active || complete)return
        lastPosition=player.currentPosition
        clock.prime(SystemClock.uptimeMillis(),lastPosition.toDouble())
        sampledAt=-100L
        player.start();active=true;invalidate()
    }
    fun pause(){
        if(active){player.pause();active=false}
    }
    fun close(){
        if(!closed){active=false;closed=true;player.release()}
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked!=MotionEvent.ACTION_DOWN || !active)return true
        if(hypot(e.x-width*.5f,e.y-height*.51f)>targetRadius())return true
        sampleClock()
        if(!clock.locked)return true
        val time=clock.at(e.eventTime).roundToInt()
        val beat=time/period
        val delta=fourthBeatDelta(time,period,lastBeat,e.eventTime-lastTap)?:return true
        lastBeat=beat;lastTap=e.eventTime
        audio+=delta
        if(complete){pause();changed()}
        invalidate()
        return true
    }
    override fun onDraw(c:Canvas){
        if(closed)return
        val w=width.toFloat();val h=height.toFloat()
        val gold=0xffffda64.toInt();val cyan=0xff6feeff.toInt()
        fun text(s:String,y:Float,size:Float,tint:Int=Color.WHITE){
            ink.color=tint;ink.textSize=h*size;c.drawText(s,w/2,h*y,ink)
        }
        ink.color=0xee241b45.toInt()
        c.drawRoundRect(0f,0f,w,h,h*.07f,h*.07f,ink)
        if(complete){
            text(if(stable)ui("校准完成","Calibrated") else ui("节奏不稳 · 建议重测","Unsteady · Retry"),.20f,.10f,gold)
            text((if(english)"Hit    ${host.opt("judge")}  →  $judgement ms" else "判定    ${host.opt("judge")}  →  $judgement ms"),.40f,.082f)
            text("MAD   ${spread(audio)} ms",.64f,.075f,cyan)
            return
        }
        val time=sampleClock()
        val beat=clickBeat(time,period)
        val phase=beat%4
        val age=time-clickTime(beat,period)
        val pulse=if(beat<0)0f else (1f-age/180f).coerceIn(0f,1f)
        text(ui("第四拍点击中央","Tap the center on beat 4"),.11f,.074f)
        for(i in 0..3){
            ink.color=if(i==phase)gold else 0x55ffffff
            c.drawCircle(w*.5f+(i-1.5f)*h*.13f,h*.216f,h*(if(i==phase).031f else .019f),ink)
        }
        val radius=targetRadius()
        ink.color=if(phase==3 && age<260)coral else violet
        c.drawCircle(w*.5f,h*.51f,radius,ink)
        ink.style=Paint.Style.STROKE;ink.strokeWidth=h*.011f
        ink.color=if(phase==3 && age<260)gold else cyan
        c.drawCircle(w*.5f,h*.51f,radius*(1.18f-.18f*pulse),ink)
        ink.style=Paint.Style.FILL
        text(when{beat<0->"·";beat==lastBeat->"✓";else->(phase+1).toString()},.57f,.17f)
        text("${audio.size} / 4",.86f,.075f,gold)
        if(audio.isNotEmpty())text("%+d ms".format(audio.last()),.96f,.06f,cyan)
        if(active)postInvalidateOnAnimation()
    }
}
