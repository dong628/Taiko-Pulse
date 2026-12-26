package dev.taiko.app

import android.media.*
import android.os.Handler
import android.os.Looper
import java.io.File

class MenuAudio(private val host:MainActivity){
    private val handler=Handler(Looper.getMainLooper())
    private val clicks=SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val select=clicks.load(host,R.raw.select,1)
    private val accept=clicks.load(host,R.raw.accept,1)
    private var current:Preview?=null
    private val live=mutableSetOf<Preview>()
    fun click(confirm:Boolean=false){
        if(host.opt("clicks",1)==1)clicks.play(if(confirm)accept else select,.68f,.68f,0,0,1f)
    }
    fun stop(){
        suspended=null
        current?.fade()
        current=null
    }
    private var suspended:Pair<File,Long>?=null
    fun pause(){
        suspended=current?.let{it.file to it.start}
        silence()
    }
    fun resume(){
        val track=suspended
        suspended=null
        if(track!=null)demo(track.first,track.second)
    }
    private fun silence(){
        live.toList().forEach{it.close()}
    }
    fun demo(file:File,start:Long){
        if(host.opt("demo",1)==0 || current?.file==file)return
        stop()
        val next=Preview(file,start)
        live+=next;current=next
        next.prepare()
    }
    private inner class Preview(val file:File,val start:Long):Runnable{
        private val player=MediaPlayer()
        private val gain=host.opt("musicVolume",65)*.006f
        private var level=0f
        private var from=0L
        private var span=0L
        private var fadingAt=0L
        private var fadingFrom=0f
        private var seeking=false
        private var closed=false

        fun prepare(){
            player.setOnErrorListener{_,_,_->close();true}
            player.setOnPreparedListener{
                if(!closed){
                    val length=it.duration.toLong()
                    if(length<=0){close();return@setOnPreparedListener}
                    from=if(start in 0 until length)start else 0L
                    span=minOf(15000L,length-from)
                    repeatClip()
                }
            }
            player.setOnCompletionListener{if(!closed && !seeking)repeatClip()}
            player.setOnSeekCompleteListener{
                if(!closed){
                    seeking=false
                    it.start()
                    android.util.Log.i("TaikoDemo","position=${it.currentPosition} span=$span")
                    run()
                }
            }
            try{player.setDataSource(file.path);player.prepareAsync()}catch(e:Exception){close()}
        }
        private fun repeatClip(){
            handler.removeCallbacks(this)
            if(fadingAt!=0L){close();return}
            volume(0f)
            seeking=true
            player.seekTo(from,MediaPlayer.SEEK_CLOSEST)
        }
        private fun volume(value:Float){
            level=value
            player.setVolume(value,value)
        }
        override fun run(){
            if(closed)return
            val now=android.os.SystemClock.uptimeMillis()
            if(fadingAt!=0L){
                val left=1f-(now-fadingAt)/200f
                if(left<=0f){close();return}
                volume(fadingFrom*left)
            }else{
                val elapsed=(player.currentPosition-from).coerceAtLeast(0)
                val remaining=span-elapsed
                if(remaining<=0){repeatClip();return}
                val envelope=minOf(1f,elapsed/minOf(650f,span*.33f),remaining/minOf(850f,span*.33f))
                volume(gain*envelope)
                if(envelope==1f && remaining>900){
                    handler.postDelayed(this,remaining-880)
                    return
                }
            }
            handler.postDelayed(this,20)
        }
        fun fade(){
            if(level<=0f){close();return}
            fadingAt=android.os.SystemClock.uptimeMillis()
            fadingFrom=level
            handler.removeCallbacks(this);run()
        }
        fun close(){
            if(closed)return
            closed=true
            handler.removeCallbacks(this)
            player.release()
            live.remove(this)
            if(current===this)current=null
        }
    }
    fun release(){silence();clicks.release()}
}
