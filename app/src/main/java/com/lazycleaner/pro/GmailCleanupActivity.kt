package com.lazycleaner.pro

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.*
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GmailCleanupActivity : Activity() {
 private lateinit var panel: LinearLayout
 private lateinit var status: TextView
 private lateinit var list: LinearLayout
 private var token: String? = null
 private var account=""
 private var busy=false
 private val entries=mutableListOf<Mail>()
 private val selected=linkedSetOf<String>()
 private var page=0
 private val authorizationCode=301
 private data class Mail(val id:String,val sender:String,val subject:String)
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val scroll=ScrollView(this)
  panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,28,24,28);setBackgroundColor(Color.rgb(8,24,47))}
  scroll.addView(panel);setContentView(scroll)
  panel.addView(text("GMAIL • SMART CLEANER",24f))
  status=text("Lidhe Gmail-in me miratimin tënd. Email-et dhe tokeni nuk ruhen nga aplikacioni.",14f)
  panel.addView(status)
  button(panel,"LIDH GMAIL / RIAUTORIZO"){authorize()}
  button(panel,"SKANO SPAM DHE REKLAMAT"){scan()}
  button(panel,"SHKËPUT NGA KY SESION"){if(!busy){token=null;account="";entries.clear();selected.clear();render();status.text="Sesioni lokal u mbyll. Lejen mund ta revokosh te llogaria Google."}}
  button(panel,"MENAXHO LEJET GOOGLE"){startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://myaccount.google.com/connections")))}
  list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};panel.addView(list)
 }
 private fun text(value:String,size:Float=14f)=TextView(this).apply{this.text=value;textSize=size;setTextColor(Color.WHITE);setPadding(8,12,8,12)}
 private fun button(parent:LinearLayout,value:String,click:()->Unit){
  parent.addView(Button(this).apply{text=value;isAllCaps=false;setOnClickListener{click()}})
 }
 private fun authorize(){
  if(busy)return
  token=null;account="";entries.clear();selected.clear();render()
  val request=AuthorizationRequest.builder().setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/gmail.modify"))).build()
  Identity.getAuthorizationClient(this).authorize(request).addOnSuccessListener{auth->
   if(auth.hasResolution()){
    try{startIntentSenderForResult(auth.pendingIntent!!.intentSender,authorizationCode,null,0,0,0)}
    catch(e:Exception){status.text="Autorizimi nuk u hap."}
   }else{token=auth.accessToken;scan()}
  }.addOnFailureListener{status.text="Autorizimi nuk u krye. Kontrollo Gmail API, klientin OAuth Android, SHA-1 dhe test users në Google Cloud."}
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=authorizationCode)return
  if(resultCode!=RESULT_OK){status.text="Autorizimi u anulua.";return}
  try{token=Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data).accessToken;scan()}
  catch(e:Exception){status.text="Google nuk dha autorizim. Provo përsëri."}
 }
 private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
 private fun api(access:String,path:String,method:String="GET"):JSONObject{
  val connection=URL("https://gmail.googleapis.com/gmail/v1/users/me/"+path).openConnection() as HttpURLConnection
  try{
   connection.requestMethod=method;connection.connectTimeout=15000;connection.readTimeout=20000
   connection.setRequestProperty("Authorization","Bearer "+access)
   if(method=="POST"){connection.doOutput=true;connection.setFixedLengthStreamingMode(0);connection.outputStream.close()}
   val code=connection.responseCode
   if(code !in 200..299)throw java.io.IOException("Gmail API HTTP "+code)
   return JSONObject(connection.inputStream.bufferedReader().use{it.readText()})
  }finally{connection.disconnect()}
 }
 private fun scan(){
  if(busy)return
  val access=token?:run{status.text="Fillimisht lidh Gmail-in.";return}
  busy=true;entries.clear();selected.clear();render();status.text="Duke kërkuar reklamat dhe spam-in..."
  Thread{
   val found=mutableListOf<Mail>()
   try{
    val owner=api(access,"profile").getString("emailAddress")
    val query="{in:spam category:promotions} -in:trash -is:starred -is:important -has:attachment -{rechnung invoice quittung bank vertrag steuer wohngeld kinderzuschlag bescheid receipt order booking payment security}"
    var cursor=""
    do{
     val data=api(access,"messages?includeSpamTrash=true&maxResults=500&q="+enc(query)+(if(cursor.isBlank())"" else "&pageToken="+enc(cursor)))
     val messages=data.optJSONArray("messages")
     if(messages!=null)for(i in 0 until messages.length()){
      val id=messages.getJSONObject(i).getString("id")
      val detail=api(access,"messages/"+enc(id)+"?format=metadata&metadataHeaders=From&metadataHeaders=Subject")
      val headers=detail.optJSONObject("payload")?.optJSONArray("headers")
      var from="";var subject=""
      if(headers!=null)for(h in 0 until headers.length()){
       val item=headers.getJSONObject(h)
       when(item.optString("name").lowercase(java.util.Locale.ROOT)){
        "from"->from=item.optString("value");"subject"->subject=item.optString("value")
       }
      }
      found.add(Mail(id,from,subject))
      if(found.size%25==0){val count=found.size;runOnUiThread{status.text="U analizuan "+count+" email-e..."}}
     }
     cursor=data.optString("nextPageToken","")
    }while(cursor.isNotBlank())
    runOnUiThread{
     account=owner;entries.addAll(found.distinctBy{it.id});selected.addAll(entries.map{it.id});page=0;busy=false
     status.text=account+" • "+entries.size+" kandidatë. Kontrolloji para kalimit në kosh.";render()
    }
   }catch(e:Exception){runOnUiThread{busy=false;status.text="Skanimi nuk përfundoi: "+e.message+". Nuk është ndryshuar asnjë email."}}
  }.start()
 }
 private fun render(){
  list.removeAllViews()
  if(entries.isEmpty())return
  val count=text("",16f)
  fun refresh(){count.text=selected.size.toString()+" / "+entries.size+" të zgjedhur"}
  refresh();list.addView(count)
  button(list,"ZGJIDH TË GJITHA"){if(!busy){selected.addAll(entries.map{it.id});render()}}
  button(list,"HIQ PËRZGJEDHJEN"){if(!busy){selected.clear();render()}}
  button(list,"KALO NË KOSH"){confirmTrash()}
  if(page>0)button(list,"FAQJA E MËPARSHME"){page--;render()}
  for(mail in entries.drop(page*50).take(50)){
   list.addView(CheckBox(this).apply{
    text=mail.sender+"\n"+mail.subject;setTextColor(Color.WHITE);isChecked=selected.contains(mail.id);isEnabled=!busy
    setOnCheckedChangeListener{_,checked->if(checked)selected.add(mail.id)else selected.remove(mail.id);refresh()}
   })
  }
  if((page+1)*50<entries.size)button(list,"FAQJA TJETËR"){page++;render()}
 }
 private fun confirmTrash(){
  if(busy||selected.isEmpty())return
  val access=token?:return
  val ids=selected.toList()
  AlertDialog.Builder(this).setTitle("Kalo "+ids.size+" email-e në kosh?")
   .setMessage("Llogaria: "+account+"\nEmail-et mund të rikthehen nga koshi i Gmail-it. Kontrollo përzgjedhjen.")
   .setNegativeButton("Anulo",null).setPositiveButton("Vazhdo"){_,_->
    busy=true;render();status.text="Duke zhvendosur..."
    Thread{
     val done=mutableListOf<String>()
     var error=""
     try{for(id in ids){api(access,"messages/"+enc(id)+"/trash","POST");done.add(id)}}
     catch(e:Exception){error=e.message?:"Gabim rrjeti"}
     runOnUiThread{
      entries.removeAll{done.contains(it.id)};selected.removeAll(done.toSet());page=0;busy=false
      status.text="Në kosh: "+done.size+" / "+ids.size+". "+error;render()
     }
    }.start()
   }.show()
 }
}
