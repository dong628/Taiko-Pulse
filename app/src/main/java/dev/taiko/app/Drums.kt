package dev.taiko.app

import java.nio.ByteBuffer
import java.nio.ByteOrder
import android.media.SoundPool

class Drums(private val context:MainActivity) {
    private external fun open(a:ByteArray,b:ByteArray):Long
    private external fun trigger(ptr:Long,id:Int):Boolean
    private external fun stop(ptr:Long)
    private val pool=SoundPool.Builder().setMaxStreams(12).build()
    private val gain=context.opt("drumVolume",100).coerceIn(0,200)/100f
    private fun pcm(id:Int)=context.resources.openRawResource(id).use{it.readBytes()}.also{ data ->
        val buf=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        for(i in 44 until data.size step 2){
            val sample=(buf.getShort(i)*gain).toInt().coerceIn(-32768,32767)
            buf.putShort(i,sample.toShort())
        }
    }
    private val don=pcm(R.raw.skin)
    private val ka=pcm(R.raw.rim)
    // SoundPool caps its volume at 1. Feed the same amplified PCM to both paths.
    private fun load(data:ByteArray):Int{
        val file=java.io.File.createTempFile("drum",".wav",context.cacheDir)
        return try{
            file.writeBytes(data)
            pool.load(file.path,1)
        }finally{file.delete()}
    }
    private val ids=intArrayOf(load(don),load(ka))
    private var ptr=0L
    init {System.loadLibrary("drums");resume()}
    fun resume(){
        if(ptr==0L)ptr=open(don,ka)
    }
    fun play(inner:Boolean){
        val id=if(inner)0 else 1
        if(ptr==0L || !trigger(ptr,id))pool.play(ids[id],1f,1f,1,0,1f)
    }
    fun pause(){if(ptr!=0L)stop(ptr);ptr=0L}
    fun release(){pause();pool.release()}
}
