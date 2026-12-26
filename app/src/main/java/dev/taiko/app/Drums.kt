package dev.taiko.app

import java.nio.ByteBuffer
import java.nio.ByteOrder
import android.media.SoundPool

class Drums(private val context:MainActivity) {
    private external fun open(a:ByteArray,b:ByteArray):Long
    private external fun trigger(ptr:Long,id:Int):Boolean
    private external fun stop(ptr:Long)
    private val pool=SoundPool.Builder().setMaxStreams(12).build()
    private var volume=context.opt("drumVolume",100)/100f
    private val classic=context.opt("classic")==1
    private val center=if(classic) R.raw.don else R.raw.skin
    private val edge=if(classic) R.raw.ka else R.raw.rim
    private val ids=intArrayOf(pool.load(context,center,1),pool.load(context,edge,1))
    private fun pcm(id:Int)=context.resources.openRawResource(id).use{it.readBytes()}.also{ data ->
        val buf=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        for(i in 44 until data.size step 2)buf.putShort(i,(buf.getShort(i)*volume).toInt().toShort())
    }
    private var don=pcm(center)
    private var ka=pcm(edge)
    private var ptr=0L
    init {System.loadLibrary("drums");resume()}
    fun resume(){
        val gain=context.opt("drumVolume",100)/100f
        if(gain!=volume){volume=gain;don=pcm(center);ka=pcm(edge)}
        if(ptr==0L)ptr=open(don,ka)
    }
    fun play(inner:Boolean){
        val id=if(inner)0 else 1
        if(ptr==0L || !trigger(ptr,id))pool.play(ids[id],volume,volume,1,0,1f)
    }
    fun pause(){if(ptr!=0L)stop(ptr);ptr=0L}
    fun release(){pause();pool.release()}
}
