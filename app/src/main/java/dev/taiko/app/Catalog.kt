package dev.taiko.app

import java.io.File
import java.text.Normalizer

fun fileKey(name:String)=Normalizer.normalize(name.replace('〜','～'),Normalizer.Form.NFC).lowercase()

fun audio(tja:File,wave:String):File{
    val dir=tja.parentFile!!.canonicalFile
    val file=File(dir,wave.replace('\\','/'))
    fun safe(f:File)=f.canonicalPath.startsWith(dir.path+"/") && f.isFile
    if(safe(file))return file
    require(file.canonicalPath.startsWith(dir.path+"/")){ui("音频路径无效","Invalid audio path")}
    val key=fileKey(file.name)
    return file.parentFile!!.listFiles()?.singleOrNull{fileKey(it.name)==key && safe(it)}
        ?:error((if(english)"Missing $wave" else "缺少 $wave"))
}

fun File.definition():String{
    require(length()<=4_000_000){ui("配置文件过大","Config too large")}
    val data=readBytes()
    val text=String(data,Charsets.UTF_8)
    return (if('�' in text)String(data,charset("Shift_JIS")) else text).removePrefix("\uFEFF")
}
data class Box(val title:String,val genre:String)
data class Group(val name:String,val genre:String,val folders:List<String>,val order:Int,val groupOrder:String)
class Catalog(val root:File,files:List<File>,val errors:MutableList<String>){
    private val boxes=mutableMapOf<File,Box>()
    private val orders=mutableMapOf<String,Int>()
    val specials=mutableSetOf<String>()
    init{
        for(file in files)try{
            val dir=file.parentFile!!
            when(file.name.lowercase()){
                "box.def","dan.def"->{
                    val tags=file.definition().lineSequence().associate{
                        it.substringBefore(':').trim().uppercase() to it.substringAfter(':',"").trim()
                    }
                    val title=tags["#TITLE"].orEmpty().ifBlank{dir.name}
                    boxes[dir]=Box(title,tags["#GENRE"].orEmpty())
                    if(title.contains("特集"))specials+=title
                }
                "order.def"->file.definition().lineSequence().filter{it.startsWith("PATH:",true)}.forEachIndexed{i,line->
                    orders[fileKey(File(dir,line.substringAfter(':').trim().replace('\\','/')).path)]=i
                }
            }
        }catch(e:Exception){errors+="${file.relativeTo(root)} · ${e.message}"}
    }
    fun group(file:File,tag:String):Group{
        val dir=file.parentFile!!
        val path=dir.relativeTo(root).path
        val parts=path.split('/').filter{it.isNotEmpty() && !it.startsWith("song-")}
        val parents=generateSequence(dir){if(it==root)null else it.parentFile}.toList().reversed()
        val folders=parents.drop(1).map{boxes[it]?.title?:it.name}
        val node=parents.lastOrNull{it in boxes}
        val box=boxes[node]
        val category=box?.title?:tag.ifBlank{if(parts.size>1)parts.first() else "未分类"}
        return Group(category,box?.genre.orEmpty(),folders,orders[fileKey(file.path)]?:Int.MAX_VALUE,
            node?.name?:category)
    }
}
fun specialMatch(name:String,metadata:String):Boolean=when{
    "东方" in name || "東方" in name -> listOf("东方","東方","touhou")
    "偶像大师" in name || "アイドルマスター" in name -> listOf("アイドルマスター","偶像大师","idolmaster","idol master","idol@ster","idol m@ster","idolm@ster","アイマス")
    else->listOf(name.removeSuffix("特集"))
}.any{it.isNotBlank() && metadata.contains(it,true)}
