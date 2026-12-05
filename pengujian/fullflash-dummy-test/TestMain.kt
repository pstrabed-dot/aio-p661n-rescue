import com.khajat.p661nrescue.usb.*
import java.io.File
var failures=0
fun check(name:String, cond:Boolean, detail:String=""){ println((if(cond) "PASS" else "FAIL")+"  "+name+if(detail.isNotEmpty()) "  [$detail]" else ""); if(!cond) failures++ }
fun main(args:Array<String>){
 val root=File(args[0])
 fun entries(dir:File, prefix:String):List<FolderEntry>{ val out=mutableListOf<FolderEntry>(); dir.listFiles()?.sortedBy{it.name}?.forEach{ if(it.isFile) out.add(FolderEntry(prefix+it.name,it.name,it.length())) }; return out }
 val all=entries(root,"")+entries(File(root,"Global"),"Global/")
 println("entries="+all.map{it.relPath})
 val scan=classifyFirmwareFolder(all)
 val gplan=planFullFlash(scan)
 check("Group: 9/9 slotted", scan.slotted.size==9, scan.slotted.keys.toString())
 check("Group: missingSlotted kosong", gplan.missingSlotted.isEmpty(), gplan.missingSlotted.toString())
 check("Group: missingOdm kosong", gplan.missingOdm.isEmpty())
 check("Group: supersFound=2", scan.supersFound==2)
 check("Group: total langkah=23", gplan.steps.size==23, "${gplan.steps.size} "+gplan.steps.map{it.target}.toString())
 check("Group: userdata ada", scan.userdata!=null)
 val rootText=File(root,"MT6833_Android_scatter.txt").readText()
 val globalText=File(root,"Global/MT6833_Android_scatter.txt").readText()
 val rootFiles=all.filter{!it.relPath.contains('/')}.associateBy{it.name.lowercase()}
 val globalFiles=all.filter{it.relPath.startsWith("Global/")}.associateBy{it.name.lowercase()}
 val splan=buildScatterPlan(parseScatter(rootText), parseScatter(globalText), rootFiles, globalFiles, SCATTER_DEFAULT_SLOTTED, includeTkv=false, includeTranfs=false, formatData=true, includePersist=false)
 check("Scatter: valid", splan.valid, "missing=${splan.missingFiles} incomplete=${splan.incompleteSlots}")
 check("Scatter: fileStepCount=17 (16 root + 1 Global super)", splan.fileStepCount==17, "${splan.fileStepCount} "+splan.steps.map{it.target}.toString())
 check("Scatter: preloader terkunci", splan.skipped.any{it.name=="preloader"&&it.kind==ScatterSkipKind.PRELOADER_LOCKED})
 check("Scatter: tkv/tranfs/persist OFF", splan.skipped.count{it.kind==ScatterSkipKind.OPTIONAL_OFF}==3, splan.skipped.toString())
 check("Scatter: globalScatterFound", splan.globalScatterFound)
 check("Scatter: globalMissing kosong", splan.globalMissing.isEmpty(), splan.globalMissing.toString())
 val pc=packageModelCheck(rootText, all.map{it.name})
 check("Scatter: model P661N", pc.verdict==PackageModelVerdict.MATCH_P661N, pc.line)
 // Upgrade scan: 10 file FIRMWARE_FILES
 val upNames=setOf("lk.img","logo.img","dtbo.img","boot.img","vendor_boot.img","vendor.img","super.img","vbmeta.img","vbmeta_system.img","vbmeta_vendor.img")
 check("Upgrade: 10/10 file ada", all.map{it.name}.containsAll(upNames))
 check("Upgrade: upFwSuper = Global/super.img", scan.upFwSuper?.relPath=="Global/super.img", "${scan.upFwSuper}")
 println(); println(if(failures==0) "SEMUA UJI LULUS" else "GAGAL: $failures"); kotlin.system.exitProcess(if(failures==0)0 else 1)
}
