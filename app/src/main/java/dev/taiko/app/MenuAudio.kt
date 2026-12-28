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
    private var inMenu=false
    private var foreground=false
    private var theme:MediaPlayer?=null
    private var ready=false
    private var playing=false
    private var level=0f
    private var goal=0f
    private val restore=Runnable{updateTheme()}
    private val envelope=object:Runnable{
        override fun run(){
            val p=theme?:return
            if(!ready)return
            if(goal>0 && !playing){
                p.start();playing=true
                android.util.Log.i("TaikoMenu","Theme fade in")
            }
            level=if(goal>level)minOf(goal,level+goal/50f) else maxOf(goal,level-.04f)
            p.setVolume(level,level)
            if(level!=goal)handler.postDelayed(this,16)
            else if(level==0f && playing){p.pause();playing=false}
        }
    }
    private fun updateTheme(){
        handler.removeCallbacks(restore)
        handler.removeCallbacks(envelope)
        goal=if(inMenu && foreground && current==null)host.opt("musicVolume",65)*.005f else 0f
        if(ready)envelope.run()
    }
    fun enter(){
        inMenu=true
        if(theme==null){
            val p=MediaPlayer()
            theme=p
            p.setOnErrorListener{_,_,_->dropTheme();true}
            p.setOnPreparedListener{
                if(theme===it){
                    ready=true
                    it.isLooping=true
                    it.setVolume(0f,0f)
                    updateTheme()
                }
            }
            try{
                host.assets.openFd(Originals.MENU).use{p.setDataSource(it.fileDescriptor,it.startOffset,it.length)}
                p.prepareAsync()
            }catch(e:Exception){
                android.util.Log.w("TaikoMenu","BGM unavailable",e)
                dropTheme()
            }
        }
        stopPreview()
    }
    private fun dropTheme(){
        handler.removeCallbacks(envelope)
        handler.removeCallbacks(restore)
        theme?.release();theme=null;ready=false;playing=false;level=0f
    }
    fun stopPreview(){
        suspended=null
        val old=current
        current=null
        old?.fade()
        // Selecting another song starts asynchronous chart loading. Avoid a burst of BGM in between.
        if(old==null)updateTheme() else handler.postDelayed(restore,240)
    }
    fun stop(){
        inMenu=false
        stopPreview()
        updateTheme()
    }
    private var suspended:Pair<File,Long>?=null
    fun pause(){
        foreground=false
        suspended=current?.let{it.file to it.start}
        silence()
        handler.removeCallbacks(envelope)
        handler.removeCallbacks(restore)
        if(playing)theme?.pause()
        playing=false;level=0f
        if(ready)theme?.setVolume(0f,0f)
    }
    fun resume(){
        foreground=true
        val track=suspended
        suspended=null
        if(track!=null)demo(track.first,track.second)
        updateTheme()
    }
    private fun silence(){
        current=null
        live.toList().forEach{it.close()}
    }
    fun demo(file:File,start:Long){
        if(!inMenu || !foreground || host.opt("demo",1)==0 || current?.file==file)return
        val old=current
        val next=Preview(file,start)
        live+=next;current=next
        old?.fade()
        updateTheme()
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
            try{
                if(Originals.isOriginal(host,file)){
                    host.assets.openFd(Originals.MENU).use{
                        player.setDataSource(it.fileDescriptor,it.startOffset,it.length)
                    }
                }else player.setDataSource(file.path)
                player.prepareAsync()
            }catch(e:Exception){close()}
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
            if(current===this){current=null;updateTheme()}
        }
    }
    fun release(){silence();dropTheme();clicks.release()}
}
