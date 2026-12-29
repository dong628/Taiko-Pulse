package dev.taiko.app

import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.FutureTask

/** All MediaPlayer operations, including start and position reads, share one looper. */
class StageAudio(path:String){
    private val thread=HandlerThread("TaikoMusic").apply{start()}
    private val audio=Handler(thread.looper)
    private val main=Handler(Looper.getMainLooper())
    private lateinit var player:MediaPlayer
    val duration:Int
    private var generation=0
    private var released=false
    var onSeek:()->Unit={}
    var onEnd:()->Unit={}
    var onError:()->Unit={}
    var sample:(Long,Int)->Unit={_,_->}

    init{
        // Prepare before attaching the stage, as the chart needs the duration.
        val ready=FutureTask<Int>{
            player=MediaPlayer()
            player.setDataSource(path)
            player.prepare()
            player.setOnSeekCompleteListener{main.post{if(!released)onSeek()}}
            player.setOnCompletionListener{
                audio.removeCallbacks(tick)
                main.post{if(!released)onEnd()}
            }
            player.setOnErrorListener{_,_,_->fail();true}
            player.duration
        }
        audio.post(ready)
        try{duration=ready.get()}catch(e:Exception){release();throw e}
    }

    private fun fail(){
        audio.removeCallbacks(tick)
        main.post{if(!released)onError()}
    }
    private fun submit(block:()->Unit){
        if(!released)audio.post{try{block()}catch(e:RuntimeException){fail()}}
    }
    private var playingId=0
    private var startStamp=0L
    private val tick=object:Runnable {
        override fun run(){
            val id=playingId
            val before=SystemClock.uptimeMillis()
            val ms=try{player.currentPosition}catch(e:IllegalStateException){fail();return}
            val now=SystemClock.uptimeMillis()
            val stamp=before+(now-before)/2
            main.post{if(!released && generation==id)sample(stamp,ms)}
            audio.postDelayed(this,if(now-startStamp<500)8L else 40L)
        }
    }
    private var appliedRate=1.0
    private var gain=1f
    private var fadeStart=0L
    private val fade=object:Runnable{
        override fun run(){
            val t=((SystemClock.uptimeMillis()-fadeStart)/500f).coerceIn(0f,1f)
            val volume=gain*t*t*(3f-2f*t)
            try{player.setVolume(volume,volume)}catch(e:IllegalStateException){fail();return}
            if(t<1f)audio.postDelayed(this,16)
        }
    }
    fun start(rate:Double,fadeIn:Boolean){
        val id=++generation
        submit{
            playingId=id
            audio.removeCallbacks(fade)
            val initial=if(fadeIn)0f else gain
            player.setVolume(initial,initial)
            if(rate!=appliedRate){
                player.playbackParams=PlaybackParams().setSpeed(rate.toFloat()).setPitch(1f)
                appliedRate=rate
            }
            startStamp=SystemClock.uptimeMillis()
            player.start()
            if(fadeIn){
                fadeStart=SystemClock.uptimeMillis()
                audio.post(fade)
            }
            audio.post(tick)
        }
    }
    fun pause(){
        generation++
        submit{audio.removeCallbacks(tick);audio.removeCallbacks(fade);player.pause()}
    }
    fun seekTo(ms:Long)=submit{player.seekTo(ms,MediaPlayer.SEEK_CLOSEST)}
    fun setVolume(gain:Float)=submit{this.gain=gain;player.setVolume(gain,gain)}
    fun release(){
        if(released)return
        released=true
        audio.post{
            audio.removeCallbacks(tick)
            audio.removeCallbacks(fade)
            if(::player.isInitialized)player.release()
            thread.quitSafely()
        }
    }
}
