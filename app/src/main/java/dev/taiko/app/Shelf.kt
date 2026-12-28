package dev.taiko.app

import android.content.Context
import java.io.File
import org.json.JSONObject

data class Entry(val file:File,val title:String,val artist:String,val levels:List<Difficulty>,
    val wave:String,val bpm:String,val genre:String,val group:Group,val meta:String,val branched:Boolean,
    val modified:Long,val jacket:String?){
    val query="$title $artist ${file.nameWithoutExtension} ${file.parentFile?.name} $wave $genre ${group.genre} ${group.name} $meta ${group.folders.joinToString("/")}"
    fun load():Pair<Song,File>{
        require(file.length()<4_000_000){ui("谱面过大","Chart too large")}
        val song=Tja.parse(file.readBytes())
        return song to audio(file,song.wave)
    }
}
data class Library(val entries:List<Entry>,val errors:List<String>,val specials:Set<String>,val exams:List<Exam>)
class Shelf(private val context:Context){
    private val index=context.getSharedPreferences("shelf1",0)
    private val roots=listOfNotNull(File(context.filesDir,"songs"),context.getExternalFilesDir("Songs"))
    @Volatile private var last:Library?=null
    @Synchronized fun scan(force:Boolean,progress:(Int,Int)->Unit):Library{
        if(!force)last?.let{return it}
        val start=android.os.SystemClock.elapsedRealtime()
        val errors=mutableListOf<String>()
        val entries=mutableListOf<Entry>()
        val obsolete=index.all.keys.toMutableSet()
        val specials=mutableSetOf<String>()
        val manifests=mutableListOf<File>()
        val tasks=mutableListOf<Pair<Catalog,File>>()
        val original=runCatching{Originals.install(context)}
            .onFailure{errors+="纸鸢 · ${it.message}"}.getOrNull()
        for(root in listOfNotNull(original)+roots){
            root.mkdirs()
            var folders=0
            val files=root.walkTopDown().onEnter{
                if(++folders%128==0)progress(folders,0)
                true
            }.maxDepth(24).onFail{f,e->errors+="${f.name} · ${e.message}"}
                .filter{it.extension.equals("tja",true)||it.extension.equals("def",true)||it.name.equals("dan.json",true)}.toList()
            val catalog=Catalog(root,files,errors)
            specials+=catalog.specials
            for(file in files)when{
                file.name.equals("dan.json",true)->manifests+=file
                file.extension.equals("tja",true)->tasks+=catalog to file
            }
        }
        var edit=index.edit()
        var parsed=0
        for((n,task) in tasks.withIndex()){
            val (catalog,file)=task
            if(n%20==0)progress(n,tasks.size)
            try{
                val stat=android.system.Os.stat(file.path)
                val modified=stat.st_mtim.tv_sec*1000+stat.st_mtim.tv_nsec/1000000
                require(stat.st_size<4_000_000){ui("谱面过大","Chart too large")}
                val key=file.path
                val stamp="v8:$modified:${stat.st_size}"
                val cached=index.getString(key,null)?.let{runCatching{JSONObject(it)}.getOrNull()}
                val obj=if(cached?.optString("stamp")==stamp)cached else{
                    val bytes=file.readBytes()
                    val song=Tja.parse(bytes)
                    val raw=String(bytes,Charsets.UTF_8)
                    val text=if('�' in raw)String(bytes,charset("Shift_JIS")) else raw
                    val tags=text.removePrefix("\uFEFF").lineSequence().filter{':' in it && !it.startsWith('#')}
                        .associate{it.substringBefore(':').trim().uppercase() to it.substringAfter(':').trim().removePrefix("--")}
                    parsed++
                    JSONObject().put("stamp",stamp).put("title",song.title).put("wave",song.wave)
                        .put("artist",tags["ARTIST"].orEmpty().ifBlank{tags["SUBTITLE"].orEmpty()})
                        .put("jacket",tags["JACKET"]?:tags["PREIMAGE"]?:tags["BGIMAGE"].orEmpty())
                        .put("genre",tags["GENRE"].orEmpty()).put("branch",song.charts.any{it.branches!=null})
                        .put("meta",tags.filterKeys{it.startsWith("TITLE")||it.startsWith("SUBTITLE")}.values.joinToString(" "))
                        .put("bpm",tags["BPM"].orEmpty()).put("levels",org.json.JSONArray().apply{
                            for(d in song.charts.map{it.difficulty()}.distinct().sortedBy{courses.indexOf(it.course)})
                                put(JSONObject().put("c",d.course).put("s",d.stars))
                        }).also{edit.putString(key,it.toString())}
                }
                obsolete.remove(key)
                // Resolve simple sibling names without canonicalizing both paths per entry.
                // Entry.load still checks canonical containment before actual playback.
                val wave=obj.getString("wave")
                if('/' in wave || '\\' in wave || !File(file.parentFile,wave).isFile)audio(file,wave)
                val genre=obj.getString("genre")
                entries+=Entry(file,obj.getString("title"),obj.getString("artist"),obj.getJSONArray("levels").let{a->
                    List(a.length()){i->a.getJSONObject(i).let{Difficulty(it.getString("c"),it.getString("s"))}}
                },obj.getString("wave"),obj.getString("bpm"),genre,catalog.group(file,genre),
                    obj.getString("meta"),obj.getBoolean("branch"),modified,if(obj.has("jacket"))obj.getString("jacket") else null)
            }catch(e:Exception){errors+="${file.relativeTo(catalog.root)} · ${e.message}"}
        }
        obsolete.forEach{edit.remove(it)}
        edit.apply()
        val exams=readExams(manifests,entries,errors)
        android.util.Log.i("TaikoShelf","tracks=${entries.size} parsed=$parsed errors=${errors.size} exams=${exams.size} ms=${android.os.SystemClock.elapsedRealtime()-start}")
        return Library(entries.sortedWith(compareBy({it.file.parentFile!=original},{it.title.lowercase()})),errors,specials,exams).also{last=it}
    }
}
