package dev.taiko.app

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

// Mono PCM16 at 48 kHz. Change pitch and attack level, never the click offset.
fun calibrationClick(period:Int,accent:Boolean):ByteArray{
    val pcm=ByteBuffer.allocate(period*48*2).order(ByteOrder.LITTLE_ENDIAN)
    pcm.position(clickTime(0,period)*48*2)
    val frequency=if(accent)1450 else 1250
    val amplitude=if(accent)26000 else 21000
    for(i in 0..1800){
        pcm.putShort((amplitude*sin(i*2*PI*frequency/48000)*exp(-i/350.0)).toInt().toShort())
    }
    return pcm.array()
}
