package org.safjran.n64plus
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.MotionEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import org.safjran.n64plus.video.EmulatorVideoSurface
import org.safjran.n64plus.video.LibretroVideoBridge
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile
class MainActivity:Activity(){
 private lateinit var video:EmulatorVideoSurface;private lateinit var status:TextView;private var romFile:File?=null
 private val handler=Handler(Looper.getMainLooper());private var monitoring=false;private var lastFrames=0L;private var lastSampleTime=0L
 private val monitorTask=object:Runnable{override fun run(){
  if(!monitoring||isFinishing)return
  try{val counters=LibretroVideoBridge.safeStats().split(";").mapNotNull{part->val pair=part.split("=",limit=2);if(pair.size==2)pair[0] to pair[1] else null}.toMap()
   val entered=counters["run_entered"]?.toLongOrNull()?:0L;val completed=counters["run_completed"]?.toLongOrNull()?:0L;val callbacks=counters["video_callbacks"]?.toLongOrNull()?:0L
   val frames=counters["frames_delivered"]?.toLongOrNull()?:0L;val size=counters["size"]?:"?";val now=System.currentTimeMillis();val elapsed=(now-lastSampleTime).coerceAtLeast(1L)
   val fps=if(lastSampleTime==0L)0.0 else (frames-lastFrames).coerceAtLeast(0L)*1000.0/elapsed;lastFrames=frames;lastSampleTime=now
   status.text=when{frames>0L->"SNES · %.1f FPS · %d frames · %s".format(fps,frames,size);callbacks>0L->"Callbacks: $callbacks; no frames delivered.";entered>completed->"retro_run bloqueado: $entered iniciadas, $completed terminadas.";completed>0L->"Core activo ($completed ciclos), esperando imagen.";else->"SNES iniciado; esperando fotogramas."}
  }catch(e:Exception){status.text="Error consultando el núcleo: ${e.message}"}
  handler.postDelayed(this,1000L)
 }}
 private fun startMonitoring(){monitoring=true;lastFrames=0L;lastSampleTime=0L;handler.removeCallbacks(monitorTask);handler.post(monitorTask)}
 private fun stopMonitoring(){monitoring=false;handler.removeCallbacks(monitorTask)}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=Color.BLACK;window.navigationBarColor=Color.BLACK;hideSystemBars();video=EmulatorVideoSurface(this)
  status=TextView(this).apply{text="●  CORE READY · SELECT ROM";setTextColor(Color.rgb(130,220,170));textSize=12f;gravity=Gravity.CENTER;setPadding(12,10,12,10)}
  val choose=Button(this).apply{text="＋ ROM";setOnClickListener{chooseFile(2)}};val start=Button(this).apply{text="▶ PLAY";setOnClickListener{startEmulation()}}
  val stop=Button(this).apply{text="■ STOP";setOnClickListener{stopMonitoring();LibretroVideoBridge.safeStop();status.text="● EMULATION STOPPED"}}
  val test=Button(this).apply{text="Test de pantalla";setOnClickListener{video.submitTestPattern();status.text="Patrón de prueba · "+video.diagnostics()}}
  val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;addView(choose,LinearLayout.LayoutParams(0,-2,1f));addView(start,LinearLayout.LayoutParams(0,-2,1f));addView(stop,LinearLayout.LayoutParams(0,-2,1f));addView(test,LinearLayout.LayoutParams(0,-2,1f))}
  fun gameButton(label:String,id:Int):Button{ return Button(this).apply{text=label;isAllCaps=false;setOnTouchListener{view,event->when(event.actionMasked){MotionEvent.ACTION_DOWN->{view.isPressed=true;LibretroVideoBridge.safeButton(id,true)};MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{view.isPressed=false;LibretroVideoBridge.safeButton(id,false)}};true}} }
  fun row(vararg buttons:Button)=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;buttons.forEach{addView(it,LinearLayout.LayoutParams(0,-1,1f))}}
  val pad=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(row(gameButton("↑",4),gameButton("Y",1),gameButton("X",9),gameButton("L",10)));addView(row(gameButton("←",6),gameButton("↓",5),gameButton("→",7),gameButton("B",0),gameButton("A",8),gameButton("R",11)));addView(row(gameButton("Select",2),gameButton("Start",3)))}
  val title=TextView(this).apply{text="N64 PLUS";setTextColor(Color.WHITE);textSize=26f;typeface=android.graphics.Typeface.DEFAULT_BOLD;gravity=Gravity.CENTER;setPadding(8,12,8,2)};val sub=TextView(this).apply{text="RETRO GAME PLAYER";setTextColor(Color.rgb(130,140,165));textSize=10f;gravity=Gravity.CENTER;setPadding(4,0,4,8)};val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;addView(choose,LinearLayout.LayoutParams(0,48,1f));addView(start,LinearLayout.LayoutParams(0,48,1f));addView(stop,LinearLayout.LayoutParams(0,48,1f));addView(test,LinearLayout.LayoutParams(0,48,1f))};val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.rgb(12,14,24));setPadding(10,6,10,10);addView(title);addView(sub);addView(status,LinearLayout.LayoutParams(-1,-2));addView(bar,LinearLayout.LayoutParams(-1,-2));addView(video,LinearLayout.LayoutParams(-1,0,1f));addView(pad,LinearLayout.LayoutParams(-1,190))};setContentView(root);for(b in listOf(choose,start,stop,test)){b.setTextColor(Color.WHITE);b.textSize=12f;b.setBackgroundColor(Color.rgb(35,40,58))};start.setBackgroundColor(Color.rgb(28,110,85));pad.setPadding(2,4,2,4);pad.setBackgroundColor(Color.rgb(18,21,34));for(i in 0 until pad.childCount){val r=pad.getChildAt(i) as LinearLayout;for(j in 0 until r.childCount){val b=r.getChildAt(j) as Button;b.setTextColor(Color.WHITE);b.textSize=15f;b.setBackgroundColor(if(b.text=="A"||b.text=="B")Color.rgb(170,70,65) else Color.rgb(38,45,65))}}
 }
 private fun chooseFile(request:Int){val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="*/*"};startActivityForResult(intent,request)}
 @Deprecated("Legacy result API retained to avoid an extra AndroidX dependency")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK)return;val uri=data?.data?:return
  try{val name=displayName(uri);if(requestCode!=2)return;val folder=File(filesDir,"roms");folder.mkdirs();val destination=File(folder,name)
   contentResolver.openInputStream(uri).use{input->requireNotNull(input){"No se pudo abrir el archivo seleccionado."};destination.outputStream().use{output->input.copyTo(output)}};romFile=destination;status.text="ROM: "+destination.name
  }catch(e:Exception){status.text="Error al copiar: "+e.message}}
 private fun displayName(uri:Uri):String{var name="selected_file";contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())name=it.getString(0)?:name};return name.replace(Regex("[^A-Za-z0-9._-]"),"_")}
 private fun resolveBundledCore():File{val installed=File(applicationInfo.nativeLibraryDir,"libbsnes.so");if(installed.isFile&&installed.length()>0L)return installed
  val dir=File(filesDir,"cores");if(!dir.exists()&&!dir.mkdirs())throw IllegalStateException("No se pudo crear el directorio de núcleos.");val dest=File(dir,"libbsnes.so");if(dest.isFile&&dest.length()>0L)return dest
  val tmp=File(dir,"libbsnes.so.tmp");ZipFile(applicationInfo.sourceDir).use{apk->val entry=apk.getEntry("lib/arm64-v8a/libbsnes.so")?:throw IllegalStateException("APK sin libbsnes.so");apk.getInputStream(entry).use{input->FileOutputStream(tmp).use{output->input.copyTo(output)}}}
  if(!tmp.renameTo(dest)){tmp.copyTo(dest,overwrite=true);tmp.delete()};if(!dest.setReadable(true,false)||dest.length()==0L)throw IllegalStateException("Core extraído inválido.");return dest}
 private fun startEmulation(){stopMonitoring();val rom=romFile;val core=try{resolveBundledCore()}catch(e:Exception){status.text="No se pudo extraer bsnes: "+(e.message?: "error");return}
  if(rom==null){status.text="Primero selecciona una ROM SNES.";return};status.text="Cargando bsnes y ROM…";val started=LibretroVideoBridge.safeStart(core.absolutePath,rom.absolutePath,filesDir.absolutePath,video);if(started)startMonitoring()else status.text="No se pudo iniciar: "+LibretroVideoBridge.safeLastError()}
 override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus)hideSystemBars()}
 private fun hideSystemBars(){window.decorView.systemUiVisibility=(android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE)}
 override fun onDestroy(){stopMonitoring();LibretroVideoBridge.safeStop();super.onDestroy()}
}