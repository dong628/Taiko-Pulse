package dev.taiko.app

import android.graphics.*
import android.media.MediaPlayer
import android.os.SystemClock
import android.view.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

// The two passes use the same MediaPlayer clock as Stage. Only one cue at a time.
class Calibration(private val host:MainActivity, private val changed:()->Unit):View(host){
    private val period=800
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;isFakeBoldText=true}
    private val player=MediaPlayer()
    private val audio=mutableListOf<Int>()
    private val visual=mutableListOf<Int>()
    private var lastBeat=-1
    private var lastTap=0L
    private var active=false
    private var closed=false
    private val samples get()=if(audio.size<12)audio else visual
    val complete get()=visual.size==12
    private val offset=host.opt("offset")
    val judgement get()=(median(audio)-offset).coerceIn(-500,500)
    val picture get()=(judgement-median(visual)).coerceIn(-500,500)
    private fun median(list:List<Int>):Int{
        if(list.isEmpty())return 0
        val sorted=list.sorted()
        return ((sorted[(sorted.size-1)/2]+sorted[sorted.size/2])/2.0).roundToInt()
    }
    private fun spread(list:List<Int>):Int{
        val center=median(list)
        return median(list.map{abs(it-center)})
    }
    val stable get()=complete && spread(audio)<=45 && spread(visual)<=45

    init{
        val file=File(host.cacheDir,"calibration-80.wav")
        // Avoid a codec loop boundary during the normal 24-tap measurement.
        val beats=80
        val length=48000*period/1000
        val bytes=length*beats*2
        if(file.length()!=bytes+44L){
            val out=ByteBuffer.allocate(44+length*2).order(ByteOrder.LITTLE_ENDIAN)
            out.put("RIFF".toByteArray()).putInt(bytes+36).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(1).putInt(48000).putInt(96000).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(bytes)
            out.position(44+length)
            for(i in 0..1800)out.putShort((21000*sin(i*2*PI*1250/48000)*exp(-i/350.0)).toInt().toShort())
            file.outputStream().use{stream->
                stream.write(out.array())
                repeat(beats-1){stream.write(out.array(),44,length*2)}
            }
        }
        player.setDataSource(file.path);player.isLooping=true;player.prepare()
        player.setVolume(.72f,.72f)
        contentDescription=ui("跟随节拍轻触","Tap to the beat")
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();start()}
    override fun onDetachedFromWindow(){close();super.onDetachedFromWindow()}
    fun start(){
        if(closed || active || complete)return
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
        val time=player.currentPosition-(SystemClock.uptimeMillis()-e.eventTime).toInt()
        val beat=Math.floorDiv(time,period)
        val delta=Math.floorMod(time,period)-period/2
        if((beat==lastBeat && e.eventTime-lastTap<period*2) || e.eventTime-lastTap<period/2 || abs(delta)>340)return true
        lastBeat=beat;lastTap=e.eventTime
        val list=samples
        list+=delta
        if(list.size==12){
            if(complete)pause() else player.setVolume(0f,0f)
            changed()
        }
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
            text((if(english)"Display    ${host.opt("visual")}  →  $picture ms" else "画面    ${host.opt("visual")}  →  $picture ms"),.56f,.082f)
            text((if(english)"MAD    ${spread(audio)} / ${spread(visual)} ms" else "中位绝对偏差    ${spread(audio)} / ${spread(visual)} ms"),.79f,.06f,cyan)
            return
        }
        val listen=audio.size<12
        val list=samples
        text(if(listen)ui("01    听节拍轻触","01    Tap to the beat") else ui("02    圆点重合时轻触","02    Tap as the dots meet"),.14f,.071f)
        text("${list.size} / 12",.257f,.066f,gold)
        if(!listen){
            val phase=player.currentPosition%period/period.toFloat()-.5f
            ink.style=Paint.Style.STROKE;ink.strokeWidth=h*.012f;ink.color=Color.WHITE
            c.drawCircle(w*.5f,h*.48f,h*.092f,ink)
            ink.style=Paint.Style.FILL
            for(sign in listOf(-1,1)){
                ink.color=if(sign==1)cyan else coral
                c.drawCircle(w*(.5f+sign*phase*.8f),h*.48f,h*.073f,ink)
            }
        }else text(if(list.isEmpty())"♪" else "%+d ms".format(list.last()),.55f,.14f,cyan)
        ink.color=0x75ffffff;ink.strokeWidth=h*.006f
        c.drawLine(.1f*w,.75f*h,.9f*w,.75f*h,ink)
        c.drawLine(.5f*w,.675f*h,.5f*w,.825f*h,ink)
        list.forEachIndexed{i,v->
            ink.color=if(i==list.lastIndex)gold else 0xb06feeff.toInt()
            c.drawCircle(w*(.5f+v/1000f),h*.75f,h*(if(i==list.lastIndex).026f else .015f),ink)
        }
        text((if(english)"Early           ${if(list.isEmpty())"—" else "%+d ms".format(median(list))}           Late" else "早                 ${if(list.isEmpty())"—" else "%+d ms".format(median(list))}                 晚"),.926f,.06f)
        if(active && !listen)postInvalidateOnAnimation()
    }
}
