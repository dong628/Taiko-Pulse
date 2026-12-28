package dev.taiko.app

import android.content.Context
import android.util.AtomicFile
import java.io.File

/** The menu streams the APK asset. The library needs real sibling paths for TJA/WAVE. */
object Originals {
    const val MENU="originals/paper_kite/Menu.ogg"
    fun isOriginal(context:Context,file:File) = file == File(context.filesDir,MUSIC)
    private const val MUSIC="originals/paper_kite/PaperKite.ogg"
    @Synchronized fun install(context:Context):File{
        val folder=File(context.filesDir,"originals/paper_kite").apply{mkdirs()}
        val stamp=context.packageManager.getPackageInfo(context.packageName,0).lastUpdateTime
        val prefs=context.getSharedPreferences("originals",0)
        for(asset in listOf(MUSIC,"originals/paper_kite/PaperKite.tja")){
            val file=File(folder,asset.substringAfterLast('/'))
            if(file.length()>0 && prefs.getLong(asset,0)==stamp)continue
            val target=AtomicFile(file)
            val out=target.startWrite()
            try{
                context.assets.open(asset).use{it.copyTo(out)}
                target.finishWrite(out)
            }catch(e:Exception){
                target.failWrite(out)
                throw e
            }
            prefs.edit().putLong(asset,stamp).apply()
        }
        return folder
    }
}
