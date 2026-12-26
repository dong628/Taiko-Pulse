package dev.taiko.app

import android.graphics.*
import android.media.MediaMetadataRetriever
import android.widget.*
import java.util.concurrent.Executors

private val images=Executors.newSingleThreadExecutor()

private fun Entry.art():Bitmap?{
    val dir=file.parentFile!!.canonicalFile
    val hint=jacket?:file.definition().lineSequence().firstOrNull{
        it.substringBefore(':').trim().uppercase() in listOf("JACKET","PREIMAGE","BGIMAGE")
    }?.substringAfter(':')?.trim().orEmpty()
    val names=listOf(hint.substringBeforeLast('.'),"cover","jacket","folder","loading","bg","background",file.nameWithoutExtension)
        .filter{it.isNotBlank()}.map{it.lowercase()}
    val options=dir.listFiles().orEmpty().filter{
        it.extension.lowercase() in listOf("png","jpg","webp","jpeg") && it.length()<=12000000 &&
            it.canonicalFile.parentFile==dir
    }
    val image=options.filter{it.nameWithoutExtension.lowercase() in names}
        .minByOrNull{names.indexOf(it.nameWithoutExtension.lowercase())}?:options.singleOrNull()
    val bytes=if(image!=null)image.readBytes() else {
        val reader=MediaMetadataRetriever()
        try{
            reader.setDataSource(audio(file,wave).path)
            reader.embeddedPicture
        }finally{reader.release()}
    }?:return null
    // Some packs prepend a UTF-8 BOM even to binary PNGs.
    val start=if(bytes.size>=3 && bytes[0]==0xef.toByte() && bytes[1]==0xbb.toByte() && bytes[2]==0xbf.toByte())3 else 0
    val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true;inSampleSize=1}
    BitmapFactory.decodeByteArray(bytes,start,bytes.size-start,opt)
    if(opt.outWidth !in 1..16384 || opt.outHeight !in 1..16384)return null
    opt.inJustDecodeBounds=false
    while(maxOf(opt.outWidth,opt.outHeight)/opt.inSampleSize>960)opt.inSampleSize*=2
    return BitmapFactory.decodeByteArray(bytes,start,bytes.size-start,opt)
}

fun LinearLayout.cover(entry:Entry?){
    val frame=FrameLayout(context)
    addView(frame,LinearLayout.LayoutParams(-1,0,1f))
    if(entry==null)return
    frame.arrive(0,0,5,.76f,-6f)
    val initial=entry.title.firstOrNull{it.isLetterOrDigit()}?.uppercaseChar()?.toString()?:"♪"
    frame.addView(Crest(context,entry.title.hashCode(),initial))
    val view=ImageView(context).apply{
        scaleType=ImageView.ScaleType.FIT_CENTER
        val d=(resources.displayMetrics.density*6).toInt()
        setPadding(d,d,d,d)
    }
    frame.addView(view)
    view.post{
        if(view.isAttachedToWindow)images.execute{
            val art=runCatching{entry.art()}.getOrNull()?:return@execute
            android.os.Handler(android.os.Looper.getMainLooper()).post{
                if(view.isAttachedToWindow){
                    frame.removeViewAt(0)
                    view.setImageBitmap(art)
                    view.arrive(0,0,0,1.08f)
                }
            }
        }
    }
}
