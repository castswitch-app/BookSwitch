
package com.bookswitch.app;
import android.app.*;import android.content.*;import android.database.Cursor;import android.net.*;import android.graphics.*;import android.graphics.pdf.PdfRenderer;import android.media.*;import android.net.Uri;import android.os.*;import android.provider.*;import android.text.*;import android.util.Base64;import android.view.*;import android.widget.*;import android.webkit.*;import android.content.pm.PackageManager;
import org.json.*;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.concurrent.*;import java.util.zip.*;import javax.net.ssl.*;
public class MainActivity extends Activity{
 SharedPreferences sp; LinearLayout root,content; TextView title; String tab="home",prevTab="books",groupBy="books",query="",sort="title",authorFilter="",libFilter="All"; JSONObject selected; AlertDialog readerDlg; Runnable sleepCheck; long sleepEndAt=0; boolean sleepEndChapter=false; int sleepTrack=-1;
 JSONArray items=new JSONArray(),wish=new JSONArray(); MediaPlayer mp; JSONObject playing; Handler h=new Handler(Looper.getMainLooper()); SeekBar seek; TextView nowTxt; boolean seeking;
 int BG, CARD, INK, MUT, ACC, LINE; List<Button> tabBtns=new ArrayList<>(); int taskGen=0; boolean scanning=false; Runnable pendingRender; TextView scanBanner,miniTitle,miniSub; LinearLayout miniBar; int scanFound=0; String scanLabel=""; boolean pickerOpen=false,advancedSrc=false; AlertDialog premiumizeDlg; volatile boolean chapterScanCancel=false,buffering=false,prewarmed=false; Map<String,String> dlProgress=new HashMap<>(); List<JSONObject> wishResults=new ArrayList<>(),discResults=new ArrayList<>(); String wishStatus="",discStatus=""; boolean wishLoading=false,discLoading=false; ImageView miniCover; Button miniPlay; ProgressBar miniProg; String miniCoverUrl=""; SeekBar nowSeek; TextView nowElapsed,nowRemain,nowChapter,nowBuffer; Set<String> onlineChapterTried=new HashSet<>(); Button nowPlayBtn,nowSpeedBtn; String nowBuiltKey=""; JSONObject coverPickItem; Map<String,String> streamCache=new HashMap<>(); Map<String,Long> streamCacheAt=new HashMap<>(); List<View> nowViewCache; Map<String,List<View>> tabViewCache=new HashMap<>(); int versionTaps=0; int readerDir=0; Runnable readerNext,readerPrev; volatile boolean chapterScanning=false; boolean isSupporter(){return sp.getBoolean("supporter_billing",false)||sp.getBoolean("supporter_dev",false);} String sha256Hex(String x){try{byte[] d=java.security.MessageDigest.getInstance("SHA-256").digest(x.getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte v:d)b.append(String.format("%02x",v));return b.toString();}catch(Exception e){return "";}} void devPin(){EditText e=new EditText(this);e.setHint("Tester PIN");e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);new AlertDialog.Builder(this).setTitle("Developer / tester unlock").setView(e).setPositiveButton("Unlock",(d,w)->{if(sha256Hex("bookswitch-tester-"+e.getText().toString().trim()).equals("00c72285e117bb893af79722b674c89bab2ffe70d70aaa3db73e15ae6ee5aa22")){sp.edit().putBoolean("supporter_dev",true).apply();toast("★ Tester supporter unlocked");settings();}else toast("Wrong PIN");}).setNegativeButton("Cancel",null).show();}
 void scheduleRender(){if(tab.equals("now")){renderNowTimes();return;}if(pendingRender!=null)h.removeCallbacks(pendingRender);pendingRender=()->{pendingRender=null;if(tab.equals("now"))renderNowTimes();else render();};h.postDelayed(pendingRender,1000);}
 void beginScan(String label){beginScan(label,null);}
 void beginScan(String label,String kind){scanning=true;scanFound=0;scanLabel=label;if(kind!=null&&(kind.equals("books")||kind.equals("audio")))tab=kind;tabViewCache.clear();if(scanBanner!=null){scanBanner.setText("⏳ "+label+": scanning…");scanBanner.setVisibility(View.VISIBLE);}render();}
 void scanTick(){scanFound++;if(scanBanner!=null&&scanning)h.post(()->scanBanner.setText("⏳ "+scanLabel+": "+scanFound+" found…"));}
 void endScan(String kind,String msg){scanning=false;preResolveLibrary();cleanExistingMetadata();autoPairAll();for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optString("cover").isEmpty())enrich(j);if(j!=null)autoOnlineChapters(j);}prefetchCovers();if(scanBanner!=null)scanBanner.setVisibility(View.GONE);if(kind!=null&&(kind.equals("books")||kind.equals("audio")))tab=kind;render();if(msg!=null)toast(msg);}
 String https(String u){return u==null?"":u.replace("http://","https://");} Map<String,String> pendingCover=new HashMap<>(),pendingInfo=new HashMap<>(); String pmPrefillFolder="",pendingReplaceKey=""; TextView nowTime; Map<String,Bitmap> coverMem=new HashMap<>(); ExecutorService ex=Executors.newFixedThreadPool(4); ExecutorService scanEx=Executors.newFixedThreadPool(2); ExecutorService searchEx=Executors.newFixedThreadPool(4); ExecutorService coverEx=Executors.newFixedThreadPool(8); ExecutorService metaEx=Executors.newFixedThreadPool(4); ExecutorService playEx=Executors.newFixedThreadPool(2); int browseGen=0;
 int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
 void theme(){String t=sp.getString("theme","pink"); if(t.equals("original")){BG=0xFF160A1E;CARD=0xFF2A1538;INK=0xFFFFFFFF;MUT=0xFFC9B8D9;ACC=0xFFFF4D7D;}else if(t.equals("paper")){BG=0xFFF6F1E7;CARD=0xFFFFFFFF;INK=0xFF201A15;MUT=0xFF6B6257;ACC=0xFFB23A48;}else if(t.equals("gold")){BG=0xFF0A0A0A;CARD=0xFF1C1A12;INK=0xFFFFFFFF;MUT=0xFFCFC4A5;ACC=0xFFFFC400;}else if(t.equals("awdible")){BG=0xFF0F1B24;CARD=0xFF1B2E3B;INK=0xFFFFFFFF;MUT=0xFFB9CBD6;ACC=0xFFF7991C;}else if(t.equals("smarty")){BG=0xFF101418;CARD=0xFF1E262E;INK=0xFFF2F5F7;MUT=0xFFA9B7C2;ACC=0xFF35C4B5;}else if(t.equals("neon")){BG=0xFF050505;CARD=0xFF141414;INK=0xFFFFFFFF;MUT=0xFFBDBDBD;ACC=0xFF00E5FF;}else{BG=0xFF000000;CARD=0xFF17171B;INK=0xFFFFFFFF;MUT=0xFFB8B8C0;ACC=0xFFFF2D78;} LINE=t.equals("paper")?0xFFE3D9C8:0xFF2C2C33;}
 protected void onCreate(Bundle b){super.onCreate(b);sp=getSharedPreferences("bookswitch",0);theme();try{items=new JSONArray(sp.getString("items","[]"));wish=new JSONArray(sp.getString("wish","[]"));}catch(Exception e){}
  migrateKinds();dedupeItems();autoPairAll();for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optString("cover").isEmpty())enrich(j);}cleanExistingMetadata();prefetchCovers();h.postDelayed(()->queueOvernightChapters(),4000);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);setContentView(root);
  LinearLayout head=new LinearLayout(this);head.setPadding(dp(16),dp(16),dp(16),dp(6));head.setGravity(Gravity.CENTER_VERTICAL);
  ImageView lg=new ImageView(this);lg.setImageResource(R.drawable.logo);lg.setScaleType(ImageView.ScaleType.CENTER_CROP);head.addView(lg,new LinearLayout.LayoutParams(dp(46),dp(46)));
  LinearLayout htx=new LinearLayout(this);htx.setOrientation(LinearLayout.VERTICAL);htx.setPadding(dp(11),0,dp(8),0);
  title=tv("BookSwitch",23,INK,true);title.setLetterSpacing(-0.01f);htx.addView(title);
  htx.addView(tv("Books ⇄ audiobooks",12,MUT,false));head.addView(htx,new LinearLayout.LayoutParams(0,-2,1));
  Button srcB=btn("＋ Source",v->sources());srcB.setTextColor(0xFFFFFFFF);bgStroke(srcB,ACC,999,ACC);head.addView(srcB);
  Button setB=btn("⚙",v->settings());setB.setContentDescription("Settings");head.addView(setB,new LinearLayout.LayoutParams(dp(46),dp(46)));root.addView(head);
  LinearLayout tabs=new LinearLayout(this);tabs.setPadding(dp(8),dp(6),dp(8),dp(10));bgStroke(tabs,CARD,0,LINE);
  for(String[] t:new String[][]{{"home","⌂\nHome"},{"books","📖\nBooks"},{"audio","🎧\nAudio"},{"wish","⭐\nWishlist"},{"discover","✨\nDiscover"}}){Button bt=btn(t[1],v->{taskGen++;tab=t[0];render();});bt.setTag(t[0]);bt.setTextSize(11);bt.setPadding(dp(2),dp(4),dp(2),dp(4));tabBtns.add(bt);LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(0,dp(58),1);tlp.setMargins(dp(3),0,dp(3),0);tabs.addView(bt,tlp);}scanBanner=tv("",13,0xFFFFFFFF,true);bgStroke(scanBanner,0xFF7A4A00,14,0xFF9A6200);scanBanner.setPadding(dp(14),dp(9),dp(14),dp(9));scanBanner.setVisibility(View.GONE);
  LinearLayout scanWrap=new LinearLayout(this);scanWrap.setPadding(dp(14),0,dp(14),dp(6));scanWrap.addView(scanBanner,new LinearLayout.LayoutParams(-1,-2));root.addView(scanWrap);
  ScrollView sv=new ScrollView(this);content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(14),dp(6),dp(14),dp(20));sv.addView(content);root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout mini=new LinearLayout(this);miniBar=mini;mini.setOrientation(LinearLayout.VERTICAL);bgStroke(mini,CARD,20,LINE);mini.setElevation(dp(8));mini.setPadding(dp(10),dp(9),dp(10),dp(9));
  LinearLayout mrow=new LinearLayout(this);mrow.setGravity(Gravity.CENTER_VERTICAL);
  miniCover=new ImageView(this);miniCover.setScaleType(ImageView.ScaleType.CENTER_CROP);bgStroke(miniCover,BG,10,LINE);mrow.addView(miniCover,new LinearLayout.LayoutParams(dp(42),dp(58)));
  LinearLayout mtx=new LinearLayout(this);mtx.setOrientation(LinearLayout.VERTICAL);mtx.setPadding(dp(10),0,dp(6),0);
  miniTitle=tv("Nothing playing",15,INK,true);miniTitle.setSingleLine(true);miniTitle.setEllipsize(TextUtils.TruncateAt.END);mtx.addView(miniTitle);
  miniSub=tv("Tap an audiobook to play",12,MUT,false);miniSub.setSingleLine(true);miniSub.setEllipsize(TextUtils.TruncateAt.END);mtx.addView(miniSub);nowTxt=miniTitle;nowTime=miniSub;
  mrow.addView(mtx,new LinearLayout.LayoutParams(0,-2,1));
  Button rw=btn("↺"+sp.getInt("skip_back",15),v->svcSeek(-sp.getInt("skip_back",15)*1000));mrow.addView(rw);
  miniPlay=btn("▶",v->svc("toggle"));miniPlay.setTextSize(18);miniPlay.setTextColor(0xFFFFFFFF);bgStroke(miniPlay,ACC,999,ACC);mrow.addView(miniPlay,new LinearLayout.LayoutParams(dp(52),dp(52)));
  mini.addView(mrow);
  miniProg=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);miniProg.setMax(1000);mini.addView(miniProg,new LinearLayout.LayoutParams(-1,dp(4)));
  seek=new SeekBar(this);seek.setVisibility(View.GONE);mini.addView(seek);
  mrow.setOnClickListener(v->nowPlaying());miniCover.setOnClickListener(v->nowPlaying());mtx.setOnClickListener(v->nowPlaying());
  LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(-1,-2);mlp.setMargins(dp(10),dp(4),dp(10),dp(6));root.addView(mini,mlp);root.addView(tabs);
  tick();render();}
 void migrateKinds(){try{boolean ch=false;JSONArray keep=new JSONArray();for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;if(isImage(j.optString("file"))||isImage(j.optString("uri"))||isExistingInfoNote(j)){ch=true;continue;}keep.put(j);}items=keep;for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;String k=kindFromName(j.optString("uri"));if(k!=null&&!k.equals(j.optString("kind"))){j.put("kind",k);ch=true;}
   if(isBadAuthor(j.optString("author"))){j.put("author","");j.put("conf",0);j.put("cover","");ch=true;} if(j.optString("title").toLowerCase().contains("andes survivors")&&!j.optBoolean("aliveCoverV17")){j.put("title","Alive: The Story of the Andes Survivors");j.put("author","Piers Paul Read");j.put("cover","");j.put("conf",0);j.put("aliveCoverV17",true);ch=true;h.postDelayed(()->enrich(j),1500);}
   String[] at=parseAuthorTitle(j.optString("file").isEmpty()?j.optString("title"):j.optString("file"));
   if(j.optString("title").toLowerCase().contains("introduction")&&!at[0].toLowerCase().contains("introduction")){j.put("title",at[0]);if(!at[1].isEmpty()&&!isBadAuthor(at[1]))j.put("author",at[1]);j.put("conf",0);ch=true;}
  }if(ch)save();}catch(Exception e){}}
 boolean isBadAuthor(String a){String x=a==null?"":a.toLowerCase().trim();return x.equals("bookrags")||x.contains("bookrags")||x.contains("sparknotes")||x.contains("cliffsnotes")||x.contains("harold bloom")||x.contains("study guide")||x.contains("summary")||x.contains("bloom's")||x.contains("bloom’s");}

 boolean isInfoExt(String n){n=n.toLowerCase();return n.endsWith(".txt")||n.endsWith(".md")||n.endsWith(".nfo")||n.endsWith(".html")||n.endsWith(".htm")||n.endsWith(".rtf")||n.endsWith(".docx")||n.endsWith(".pdf");}
 String stemOf(String n){String b=n==null?"":n;int sl=Math.max(b.lastIndexOf('/'),b.lastIndexOf('\\'));if(sl>=0)b=b.substring(sl+1);return b.replaceAll("\\.[^.]+$","");}
 boolean isGenericInfoName(String name){String st=norm(stemOf(name));return st.equals("info")||st.equals("description")||st.equals("readme")||st.equals("read me")||st.equals("notes")||st.equals("note")||st.equals("about")||st.equals("details")||st.equals("metadata")||st.equals("audiobook info")||st.equals("book info")||st.endsWith(" info")||st.endsWith(" description")||st.contains("nfo");}
 boolean isAudioInfoNote(String name,String groupName,boolean hasAudio,Set<String> audioStems){
  if(name==null||!isInfoExt(name))return false;String ln=name.toLowerCase();
  if(ln.endsWith(".nfo")||isGenericInfoName(name))return true;
  if(!hasAudio)return false;
  boolean soft=ln.endsWith(".txt")||ln.endsWith(".md")||ln.endsWith(".html")||ln.endsWith(".htm")||ln.endsWith(".rtf");
  String st=norm(stemOf(name));
  if(groupName!=null&&st.equals(norm(groupName)))return true;
  if(audioStems!=null)for(String a:audioStems){String an=norm(a);if(st.equals(an)||st.startsWith(an+" ")||an.startsWith(st+" "))return true;}
  return soft&&groupName!=null;
 }
 boolean isExistingInfoNote(JSONObject j){
  if(j==null||!j.optString("kind").equals("books"))return false;String f=j.optString("file");if(f.isEmpty())f=j.optString("title");
  if(isGenericInfoName(f)&&isInfoExt(f))return true;
  String ln=f.toLowerCase();boolean soft=ln.endsWith(".txt")||ln.endsWith(".md")||ln.endsWith(".nfo")||ln.endsWith(".html")||ln.endsWith(".htm")||ln.endsWith(".rtf");
  if(!soft)return false;
  for(int i=0;i<items.length();i++){JSONObject a=items.optJSONObject(i);if(a!=null&&a.optString("kind").equals("audio")&&a.optString("library").equals(j.optString("library"))&&norm(a.optString("title")).equals(norm(j.optString("title")))){
   try{if(a.optString("desc").isEmpty()&&!j.optString("desc").isEmpty())a.put("desc",j.optString("desc"));}catch(Exception e){}return true;}}
  return false;
 }
 String readInfoText(String uri,String auth,String name){
  String ln=name==null?"":name.toLowerCase();if(!(ln.endsWith(".txt")||ln.endsWith(".md")||ln.endsWith(".nfo")||ln.endsWith(".html")||ln.endsWith(".htm")||ln.endsWith(".rtf")))return "";
  try{InputStream in=null;
   if(uri.startsWith("content:")||uri.startsWith("file:"))in=getContentResolver().openInputStream(Uri.parse(uri));
   else{String u=uri;if(u.startsWith("premiumize://"))u=pmResolve(u.substring(13),(auth==null?"":auth).replace("pm:",""),name);
    HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();c.setConnectTimeout(5000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","BookSwitch/2.1");
    String ba=pmBasicAuth(auth);if(ba!=null&&ba.startsWith("Basic "))c.setRequestProperty("Authorization",ba);in=c.getInputStream();}
   if(in==null)return "";ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while(o.size()<32768&&(n=in.read(b))>0)o.write(b,0,Math.min(n,32768-o.size()));in.close();
   String t=new String(o.toByteArray(),StandardCharsets.UTF_8);
   t=t.replaceAll("(?is)<[^>]+>"," ").replaceAll("\\\\[a-z]+-?\\d* ?"," ").replaceAll("[{}]"," ");
   return t.replaceAll("\\s+"," ").trim();
  }catch(Exception e){return "";}
 }
 void noteInfo(String groupKey,String uri,String name,String auth){
  String key=(groupKey==null||groupKey.isEmpty())?"root:"+currentLibrary:groupKey;
  String text=readInfoText(uri,auth,name);if(text.length()>4000)text=text.substring(0,4000);
  if(!text.isEmpty())pendingInfo.put(key,text);
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optString("kind").equals("audio")&&(key.equals(j.optString("group"))||key.equals("root:"+j.optString("library")))){
   try{if(!text.isEmpty()&&j.optString("desc").isEmpty())j.put("desc",text);
    java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)Narrated by:?\\s*([^,.;]+)").matcher(text);
    if(m.find()&&j.optString("narrator").isEmpty())j.put("narrator",m.group(1).trim());}catch(Exception e){}}}
  save();
 }
 void applyPendingInfo(JSONObject j,String groupKey){
  String text=pendingInfo.get(groupKey);if(text==null)text=pendingInfo.get("root:"+currentLibrary);if(text==null||text.isEmpty())return;
  try{if(j.optString("desc").isEmpty())j.put("desc",text);
   java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)Narrated by:?\\s*([^,.;]+)").matcher(text);
   if(m.find()&&j.optString("narrator").isEmpty())j.put("narrator",m.group(1).trim());}catch(Exception e){}
 }
 String kindFromName(String n){n=n.toLowerCase();int q=n.indexOf('?');if(q>0)n=n.substring(0,q);if(n.endsWith(".epub")||n.endsWith(".pdf")||n.endsWith(".txt")||n.endsWith(".md")||n.endsWith(".mobi")||n.endsWith(".azw")||n.endsWith(".azw3")||n.endsWith(".fb2")||n.endsWith(".html")||n.endsWith(".htm")||n.endsWith(".rtf")||n.endsWith(".docx"))return "books";if(n.endsWith(".mp3")||n.endsWith(".m4a")||n.endsWith(".m4b")||n.endsWith(".ogg")||n.endsWith(".flac")||n.endsWith(".aac"))return "audio";return null;}
 void addProfile(String n){try{JSONArray a=new JSONArray(sp.getString("profiles","[]"));for(int i=0;i<a.length();i++)if(n.equals(a.optString(i)))return;a.put(n);sp.edit().putString("profiles",a.toString()).apply();}catch(Exception e){}}
 Set<String> allProfiles(){Set<String> libs=new TreeSet<>();try{JSONArray a=new JSONArray(sp.getString("profiles","[]"));for(int i=0;i<a.length();i++)libs.add(a.optString(i));}catch(Exception e){}for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null)libs.add(j.optString("library","My Library"));}return libs;}
 void tick(){h.postDelayed(()->{try{PlaybackService sv=PlaybackService.instance;if(sv!=null&&playing!=null){int dur=sv.duration(),pos=sv.position();seek.setMax(Math.max(1,dur));if(!seeking)seek.setProgress(pos);playing.put("pos",pos);playing.put("dur",dur);playing.put("track",sv.track);if(dur>0){JSONArray trk=playing.optJSONArray("tracks");int nt=trk==null?1:Math.max(1,trk.length());playing.put("frac",Math.min(1,(sv.track+(double)pos/dur)/nt));if(playing.optDouble("frac")>0.01&&playing.optDouble("frac")<0.99)playing.put("status","Reading/listening");}if(sv.isPlaying()){sv.error="";sv.buffering=false;buffering=false;}miniTitle.setText(playing.optString("title"));miniSub.setText(sv.chapterName()+"  •  "+fmt(pos)+" / -"+fmt(Math.max(0,dur-pos)));miniPlay.setText(sv.isPlaying()?"⏸":sv.buffering?"◌":"▶");if(sv.buffering&&!sv.isPlaying())miniSub.setText("Buffering stream…");else if(sv.error!=null&&!sv.error.isEmpty())miniSub.setText(sv.error);if(nowPlayBtn!=null&&tab.equals("now"))nowPlayBtn.setText(sv.isPlaying()?"⏸":sv.buffering?"◌":"▶");if(nowBuffer!=null)nowBuffer.setVisibility(sv.buffering&&!sv.isPlaying()?View.VISIBLE:View.GONE);if(dur>0&&pos>dur*0.8&&!prewarmed){prewarmed=true;prewarmNext();}if(dur>0)miniProg.setProgress((int)(1000L*pos/dur));String cu=https(playing.optString("cover"));if(!cu.isEmpty()&&!cu.equals(miniCoverUrl)){miniCoverUrl=cu;loadImg(cu,miniCover);}save();if(tab.equals("now"))renderNowTimes();}}catch(Exception e){}tick();},1000);}
 String fmt(long ms){long sec=ms/1000;return String.format(Locale.UK,"%d:%02d:%02d",sec/3600,(sec%3600)/60,sec%60);}
 void svc(String a){Intent i=new Intent(this,PlaybackService.class);i.setAction(a);startService(i);}
 void svcSeek(int d){Intent i=new Intent(this,PlaybackService.class);i.setAction("seekrel");i.putExtra("ms",d);startService(i);}
 void svcSeekTo(int p){Intent i=new Intent(this,PlaybackService.class);i.setAction("seek");i.putExtra("ms",p);startService(i);}
 TextView tv(String s,int sz,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sz);t.setTextColor(c);t.setLineSpacing(0,1.12f);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));return t;}
 Button btn(String s,View.OnClickListener l){Button b=new Button(this);b.setText(s);b.setSingleLine(false);b.setMaxLines(2);b.setEllipsize(TextUtils.TruncateAt.END);b.setGravity(Gravity.CENTER);b.setTextColor(INK);b.setTextSize(13);b.setAllCaps(false);b.setMinHeight(dp(44));b.setPadding(dp(10),dp(7),dp(10),dp(7));b.setStateListAnimator(null);bgStroke(b,CARD,999,LINE);b.setOnClickListener(l);press(b);return b;}
 void GradientDrawableBg(View v,int c,int r){bgStroke(v,c,r,c);}
 void bgStroke(View v,int c,int r,int stroke){android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();g.setColor(c);g.setCornerRadius(dp(r));g.setStroke(dp(1),stroke);v.setBackground(g);}
 void styleTabs(){for(Button b:tabBtns){boolean on=b.getTag()!=null&&b.getTag().equals(tab)||(tab.equals("now")&&"audio".equals(b.getTag()))||(tab.equals("source")&&b.getTag().equals(prevTab));bgStroke(b,on?ACC:BG,16,on?ACC:BG);b.setTextColor(on?0xFFFFFFFF:MUT);b.setTypeface(Typeface.create("sans-serif-medium",on?Typeface.BOLD:Typeface.NORMAL));}}
 void styleInput(EditText e){e.setTextColor(INK);e.setHintTextColor(MUT);e.setTextSize(15);e.setSingleLine(true);e.setPadding(dp(16),dp(12),dp(16),dp(12));bgStroke(e,CARD,999,LINE);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50));lp.setMargins(0,dp(8),0,dp(8));e.setLayoutParams(lp);}
 TextView section(String s){TextView t=tv(s,22,INK,true);t.setLetterSpacing(-0.01f);t.setPadding(0,dp(4),0,dp(2));return t;}
 void press(View v){v.setOnTouchListener((a,e)->{if(e.getAction()==MotionEvent.ACTION_DOWN)a.animate().scaleX(.97f).scaleY(.97f).setDuration(80).start();if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL)a.animate().scaleX(1).scaleY(1).setDuration(160).start();return false;});}
 LinearLayout card(){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(14),dp(13),dp(14),dp(13));bgStroke(c,CARD,16,LINE);c.setElevation(dp(2));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(10);c.setLayoutParams(lp);press(c);return c;}
 void save(){sp.edit().putString("items",items.toString()).putString("wish",wish.toString()).apply();}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 void open(String u){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(u)));}catch(Exception e){toast("No app for that link");}}
 String esc(String s){try{return URLEncoder.encode(s,"UTF-8");}catch(Exception e){return s;}} String escPath(String s){return Uri.encode(s==null?"":s);}
 List<JSONObject> list(String kind){dedupeItems();List<JSONObject> o=new ArrayList<>();for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&kind.equals(j.optString("kind")))o.add(j);}
  String prof=sp.getString("profile","All libraries"); o.removeIf(j->!(prof.equals("All libraries")||prof.equals(j.optString("library","My Library")))||!(query.isEmpty()||(j.optString("title")+" "+j.optString("author")+" "+j.optString("series")).toLowerCase().contains(query.toLowerCase()))||!(authorFilter.isEmpty()||authorFilter.equals(j.optString("author")))||!filterMatch(j));
  o.sort((a,b)->{int c;if(sort.equals("author")){c=a.optString("author").compareToIgnoreCase(b.optString("author"));if(c==0)c=seriesCompare(a,b);}else if(sort.equals("series"))c=seriesCompare(a,b);else if(sort.equals("recent"))c=Long.compare(b.optLong("added"),a.optLong("added"));else if(sort.equals("progress"))c=Double.compare(b.optDouble("frac"),a.optDouble("frac"));else c=a.optString("title").compareToIgnoreCase(b.optString("title"));return c;});return o;}
 boolean isOffline(JSONObject j){if(!j.optString("local").isEmpty()||j.optBoolean("offline"))return true;JSONArray tr=j.optJSONArray("tracks");if(tr!=null&&tr.length()>0){for(int i=0;i<tr.length();i++)if(tr.optJSONObject(i).optString("local").isEmpty())return false;return true;}return false;}
 boolean filterMatch(JSONObject j){double f=j.optDouble("frac");String st=j.optString("status");
  if(libFilter.equals("In Progress"))return (f>0.01&&f<0.99)||st.contains("Reading");
  if(libFilter.equals("Unread"))return f<=0.01&&!st.equals("Finished");
  if(libFilter.equals("Finished"))return st.equals("Finished")||f>=0.99;
  if(libFilter.equals("Offline"))return isOffline(j);return true;}
 void render(){styleTabs();if(miniBar!=null)miniBar.setVisibility(tab.equals("now")?View.GONE:View.VISIBLE);content.removeAllViews();if(tab.equals("home")){renderHome();return;}if(tab.equals("wish")){renderWish();return;}if(tab.equals("discover")){renderDiscover();return;}if(tab.equals("source")){renderSource();return;}if(tab.equals("now")){renderNow();return;}
  String cacheKey=tab+"|"+groupBy+"|"+sp.getString("view_mode","list")+"|"+sp.getInt("grid_cols",0)+"|"+(selected==null?"":selected.optString("id")+selected.optString("title"))+"|"+query+"|"+sort+"|"+authorFilter+"|"+libFilter+"|"+sp.getString("profile","All libraries")+"|"+scanning+"|"+items.toString().hashCode()+"|"+getResources().getDisplayMetrics().widthPixels;
  List<View> cached=tabViewCache.get(cacheKey);if(cached!=null){for(View v:cached){if(v.getParent()instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);content.addView(v);}return;}
  int wdp0=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);boolean wide=wdp0>=900;LinearLayout host=content;
  if(wide){LinearLayout split=new LinearLayout(this);LinearLayout left=new LinearLayout(this);left.setOrientation(LinearLayout.VERTICAL);split.addView(left,new LinearLayout.LayoutParams(0,-2,3));LinearLayout det=detailPane();LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(0,-2,2);dlp.setMargins(dp(14),0,0,0);split.addView(det,dlp);content.addView(split);host=left;}
  host.addView(section(tab.equals("books")?"Your books":"Your audiobooks"));
  host.addView(tv("Your chosen folders only · stream or download offline",13,MUT,false));
  EditText q=new EditText(this);q.setHint("🔎  Search title, author or series");q.setText(query);styleInput(q);q.addTextChangedListener(new TextWatcher(){public void afterTextChanged(Editable e){query=e.toString();scheduleRender();}public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){}});host.addView(q);
  LinearLayout row=new LinearLayout(this);row.addView(btn("Sort: "+(sort.equals("recent")?"Recent":sort.substring(0,1).toUpperCase()+sort.substring(1))+" ▾",v->{String[] so={"Title","Author","Series","Recent","In Progress"};new AlertDialog.Builder(this).setTitle("Sort by").setItems(so,(d,w)->{sort=w==4?"progress":so[w].toLowerCase();tabViewCache.clear();render();}).show();}));
  row.addView(btn(authorFilter.isEmpty()?"Author filter":"Author: "+authorFilter,v->authorPick()));row.addView(btn("👤 "+sp.getString("profile","All libraries"),v->profilePick()));row.addView(btn("Group: "+groupLabel()+" ▾",v->{String[] g={"Books","Series","Authors","Narrators"};new AlertDialog.Builder(this).setTitle("Group by").setItems(g,(d,w)->{groupBy=g[w].toLowerCase();tabViewCache.clear();render();}).show();}));
   row.addView(btn(sp.getString("view_mode","list").equals("cover")?"▦ Cover grid":"☰ List",v->{sp.edit().putString("view_mode",sp.getString("view_mode","list").equals("cover")?"list":"cover").apply();tabViewCache.clear();render();}));
   row.addView(btn("Columns: "+(sp.getInt("grid_cols",0)==0?"Auto":sp.getInt("grid_cols",0)),v->{int[] c={0,1,2,3,4,5};String[] cn={"Auto","1","2","3","4","5"};new AlertDialog.Builder(this).setTitle("Grid columns").setItems(cn,(d,w)->{sp.edit().putInt("grid_cols",c[w]).apply();tabViewCache.clear();render();}).show();}));
   row.addView(btn("↻ Rescan",v->rescan()));HorizontalScrollView rowHsv=new HorizontalScrollView(this);rowHsv.setHorizontalScrollBarEnabled(false);rowHsv.addView(row);host.addView(rowHsv);
  HorizontalScrollView hsv=new HorizontalScrollView(this);hsv.setHorizontalScrollBarEnabled(false);hsv.setPadding(0,dp(4),dp(16),dp(4));LinearLayout pills=new LinearLayout(this);pills.setPadding(0,0,dp(16),0);
  for(String f:new String[]{"All","In Progress","Unread","Finished","Offline"}){Button pb=btn((f.equals(libFilter)?"● ":"")+f,v->{libFilter=f;tabViewCache.clear();render();});pb.setTextSize(12);pb.setPadding(dp(14),dp(6),dp(14),dp(6));if(f.equals(libFilter))GradientDrawableBg(pb,ACC,14);LinearLayout.LayoutParams plp=new LinearLayout.LayoutParams(-2,-2);plp.setMargins(dp(3),dp(2),dp(3),dp(2));pills.addView(pb,plp);}
  hsv.addView(pills);host.addView(hsv);
  List<JSONObject> o=list(tab);
   if(!groupBy.equals("books"))o.sort((a,b)->{int c=groupKey(a).compareToIgnoreCase(groupKey(b));return c!=0?c:seriesCompare(a,b);});
   if(o.isEmpty()){LinearLayout c=card();c.addView(tv(scanning?"Scanning…":tab.equals("books")?"No books yet":"No audiobooks yet",18,INK,true));c.addView(tv(scanning?"Hang tight — results appear in one go when the scan finishes.":"Tap ＋ Source and pick ONE folder — e.g. Premiumize “My Audiobooks”, not the whole account. That keeps family libraries separate.",14,MUT,false));if(!scanning)c.addView(btn("Add a source",v->sources()));host.addView(c);}
   else{boolean coverMode=sp.getString("view_mode","list").equals("cover");int cols=sp.getInt("grid_cols",0);if(cols<=0)cols=coverMode?(wdp0>=900?3:wdp0>=600?3:2):(wdp0>=900?2:wdp0>=600?2:1);
    LinearLayout row2=null;int col=0;String lastGroup=null;
    for(JSONObject j:o){if(!groupBy.equals("books")&&!groupKey(j).equals(lastGroup)){lastGroup=groupKey(j);row2=null;col=0;TextView gh=tv(lastGroup,16,ACC,true);gh.setPadding(dp(4),dp(14),0,dp(4));host.addView(gh);}
     if(row2==null||col>=cols){row2=new LinearLayout(this);host.addView(row2);col=0;}
     View card=coverMode?coverCard(j):itemCard(j);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row2.addView(card,lp);col++;}
    if(row2!=null&&col<cols)for(int i=col;i<cols;i++)row2.addView(new View(this),new LinearLayout.LayoutParams(0,-2,1));}
  List<View> snap=new ArrayList<>();for(int i=0;i<content.getChildCount();i++)snap.add(content.getChildAt(i));tabViewCache.clear();tabViewCache.put(cacheKey,snap);}

 String groupLabel(){return groupBy.substring(0,1).toUpperCase()+groupBy.substring(1);}
 String groupKey(JSONObject j){if(groupBy.equals("series"))return j.optString("series").isEmpty()?"No series":j.optString("series");if(groupBy.equals("authors"))return j.optString("author").isEmpty()?"Unknown author":j.optString("author");if(groupBy.equals("narrators")){String n=j.optString("narrator");if(n.isEmpty())n=j.optString("reader");return n.isEmpty()?"Narrator unknown":n;}return "";}
 View coverCard(JSONObject j){LinearLayout c=card();c.setPadding(dp(10),dp(10),dp(10),dp(10));ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);bgStroke(iv,BG,12,LINE);iv.setElevation(dp(3));String cov=https(j.optString("cover"));if(!cov.isEmpty())loadImg(cov,iv);else placeholderCover(iv,j);c.addView(iv,new LinearLayout.LayoutParams(-1,dp(170)));
  TextView tt=tv(j.optString("title"),15,INK,true);tt.setMaxLines(2);tt.setEllipsize(TextUtils.TruncateAt.END);tt.setPadding(0,dp(8),0,0);c.addView(tt);
  TextView au=tv(j.optString("author"),12,MUT,false);au.setMaxLines(1);au.setEllipsize(TextUtils.TruncateAt.END);c.addView(au);
  if(j.optDouble("frac")>0.01&&j.optDouble("frac")<0.99){ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);pb.setMax(100);pb.setProgress((int)(j.optDouble("frac")*100));c.addView(pb);}
  LinearLayout r=new LinearLayout(this);Button act=btn(j.optString("kind").equals("audio")?"▶ Play":"📖 Read",v->{if(j.optString("kind").equals("audio"))play(j,0);else read(j);});act.setTextColor(0xFFFFFFFF);bgStroke(act,ACC,999,ACC);r.addView(act,new LinearLayout.LayoutParams(0,dp(44),1));r.addView(btn("⋯",v->itemMenu(j)),new LinearLayout.LayoutParams(dp(46),dp(44)));c.addView(r);
  c.setOnClickListener(v->{int w=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);if(w>=900){selected=j;tabViewCache.clear();render();}else if(j.optString("kind").equals("audio"))play(j,0);else read(j);});
  c.setOnLongClickListener(v->{itemMenu(j);return true;});return c;}
 LinearLayout detailPane(){LinearLayout d=card();d.setPadding(dp(18),dp(18),dp(18),dp(18));
  if(selected==null){d.addView(tv("Choose a book",20,INK,true));d.addView(tv("Pick a cover on the left and its details, progress and actions will appear here.",14,MUT,false));return d;}
  JSONObject j=selected;ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);bgStroke(iv,BG,14,LINE);String cov=https(j.optString("cover"));if(!cov.isEmpty())loadImg(cov,iv);else placeholderCover(iv,j);
  LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(dp(170),dp(240));ilp.gravity=Gravity.CENTER_HORIZONTAL;ilp.bottomMargin=dp(14);d.addView(iv,ilp);
  d.addView(tv(j.optString("title"),22,INK,true));d.addView(tv(j.optString("author"),15,MUT,false));
  if(!j.optString("series").isEmpty())d.addView(tv("📚 "+j.optString("series")+(j.optDouble("seriesNo")>0?" · Book "+fmtNo(j.optDouble("seriesNo")):""),13,ACC,true));
  if(!j.optString("narrator").isEmpty())d.addView(tv("🎙 "+j.optString("narrator"),13,MUT,false));
  d.addView(tv("👤 "+j.optString("library","My Library")+"  ·  "+(isOffline(j)?"⬇ Offline":"☁ Cloud")+(linked(j)!=null?"  ·  ⇄ Paired":""),13,MUT,false));
  if(j.optDouble("frac")>0){d.addView(tv(Math.round(j.optDouble("frac")*100)+"% "+(j.optString("kind").equals("audio")?"listened":"read"),13,INK,true));ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);pb.setMax(100);pb.setProgress((int)(j.optDouble("frac")*100));d.addView(pb);}
  if(!j.optString("desc").isEmpty())d.addView(tv(j.optString("desc"),14,MUT,false));
  Button act=btn(j.optString("kind").equals("audio")?(j.optDouble("frac")>0.01?"▶ Continue listening":"▶ Play"):(j.optDouble("frac")>0.01?"📖 Continue reading":"📖 Read"),v->{if(j.optString("kind").equals("audio"))play(j,0);else read(j);});act.setTextColor(0xFFFFFFFF);bgStroke(act,ACC,999,ACC);d.addView(act,new LinearLayout.LayoutParams(-1,dp(52)));
  d.addView(btn(linked(j)!=null?"⇄ Switch side":"⇄ Pair with "+(j.optString("kind").equals("audio")?"E-Book":"Audiobook"),v->switchSide(j)),new LinearLayout.LayoutParams(-1,dp(48)));
  d.addView(btn("⋯ More options",v->itemMenu(j)),new LinearLayout.LayoutParams(-1,dp(48)));return d;}
 void renderHome(){content.addView(section("Home"));content.addView(tv("Continue, recently added and your library at a glance",13,MUT,false));
  int nb=0,na=0,fin=0;List<JSONObject> cont=new ArrayList<>(),recent=new ArrayList<>();
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;if(j.optString("kind").equals("audio"))na++;else nb++;if(j.optString("status").equals("Finished")||j.optDouble("frac")>=0.99)fin++;if(j.optDouble("frac")>0.01&&j.optDouble("frac")<0.99)cont.add(j);recent.add(j);}
  cont.sort((a,b)->Double.compare(b.optDouble("frac"),a.optDouble("frac")));recent.sort((a,b)->Long.compare(b.optLong("added"),a.optLong("added")));
  LinearLayout stats=new LinearLayout(this);for(String[] st:new String[][]{{nb+"","Books"},{na+"","Audiobooks"},{fin+"","Finished"}}){LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);TextView n=tv(st[0],24,INK,true);n.setGravity(Gravity.CENTER);c.addView(n);TextView l=tv(st[1],12,MUT,false);l.setGravity(Gravity.CENTER);c.addView(l);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(8),dp(4),dp(4));stats.addView(c,lp);}content.addView(stats);
  if(items.length()==0){LinearLayout c=card();c.addView(tv("Add your first folder",18,INK,true));c.addView(tv("Pick one Google Drive, Premiumize or local folder — family libraries stay separate.",14,MUT,false));c.addView(btn("＋ Add a source",v->sources()));content.addView(c);return;}
  homeShelf("▶ Continue",cont);homeShelf("🆕 Recently added",recent);
  LinearLayout r=new LinearLayout(this);r.addView(btn("📖 Books",v->{tab="books";render();}),new LinearLayout.LayoutParams(0,dp(48),1));r.addView(btn("🎧 Audio",v->{tab="audio";render();}),new LinearLayout.LayoutParams(0,dp(48),1));r.addView(btn("↻ Rescan",v->rescan()),new LinearLayout.LayoutParams(0,dp(48),1));content.addView(r);}
 void homeShelf(String title,List<JSONObject> list){if(list.isEmpty())return;content.addView(section(title));int wdp=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);int cols=wdp>=900?3:wdp>=600?2:1;LinearLayout row=null;int n=Math.min(6,list.size());
  for(int i=0;i<n;i++){if(i%cols==0){row=new LinearLayout(this);content.addView(row);}LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(itemCard(list.get(i)),lp);}
  if(row!=null&&n%cols!=0)for(int i=n%cols;i<cols;i++)row.addView(new View(this),new LinearLayout.LayoutParams(0,-2,1));}
 void authorPick(){Set<String>s=new TreeSet<>();for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&tab.equals(j.optString("kind"))&&!j.optString("author").isEmpty())s.add(j.optString("author"));}List<String>a=new ArrayList<>();a.add("All authors");a.addAll(s);new AlertDialog.Builder(this).setTitle("Author").setItems(a.toArray(new String[0]),(d,w)->{authorFilter=w==0?"":a.get(w);render();}).show();}
 View itemCard(JSONObject j){LinearLayout c=card();c.setPadding(dp(11),dp(11),dp(11),dp(11));c.setElevation(dp(3));LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
  ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(60),dp(90)));iv.setScaleType(ImageView.ScaleType.CENTER_CROP);bgStroke(iv,BG,10,LINE);iv.setElevation(dp(3));
  String cov=https(j.optString("cover"));if(!cov.isEmpty())loadImg(cov,iv);else placeholderCover(iv,j);top.addView(iv);
  LinearLayout tx=new LinearLayout(this);tx.setOrientation(LinearLayout.VERTICAL);tx.setPadding(dp(12),0,dp(6),0);
  TextView tt=tv(j.optString("title"),17,INK,true);tt.setMaxLines(2);tt.setEllipsize(TextUtils.TruncateAt.END);tx.addView(tt);
  TextView authTv=tv(j.optString("author","Unknown author"),13,MUT,false);authTv.setMaxLines(2);authTv.setEllipsize(TextUtils.TruncateAt.END);tx.addView(authTv);
  JSONArray tr=j.optJSONArray("tracks");boolean off=!j.optString("local").isEmpty()||j.optBoolean("offline");if(!off&&tr!=null&&tr.length()>0){off=true;for(int i=0;i<tr.length();i++)if(tr.optJSONObject(i).optString("local").isEmpty())off=false;}String meta=(j.optString("series").isEmpty()?"":"📚 "+j.optString("series")+(j.optDouble("seriesNo")>0?" · Book "+fmtNo(j.optDouble("seriesNo")):"")+"  ")+(tr!=null&&tr.length()>1?tr.length()+" chapters":j.optJSONArray("chapters")!=null&&j.optJSONArray("chapters").length()>0?j.optJSONArray("chapters").length()+" chapters":"")+(linked(j)!=null?"  ⇄ Paired":"")+(off?"  ⬇ Offline":"  ☁ Cloud")+(j.optInt("conf")>0?"  •  match "+j.optInt("conf")+"%":"");
  TextView metaTv=tv(meta.trim(),11,INK,true);metaTv.setMaxLines(2);metaTv.setPadding(dp(8),dp(3),dp(8),dp(3));bgStroke(metaTv,BG,999,LINE);LinearLayout.LayoutParams mlp2=new LinearLayout.LayoutParams(-2,-2);mlp2.topMargin=dp(5);mlp2.bottomMargin=dp(4);metaTv.setLayoutParams(mlp2);tx.addView(metaTv);
  tx.addView(tv("👤 "+j.optString("library","My Library"),11,MUT,false));String dlp=dlProgress.get(j.optString("id"));if(dlp!=null){tx.addView(tv("⬇ "+dlp,12,ACC,true));ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);pb.setIndeterminate(true);tx.addView(pb);}
  top.addView(tx,new LinearLayout.LayoutParams(0,-2,1));
  Button act=btn(j.optString("kind").equals("audio")?"▶":"📖",v->{if(j.optString("kind").equals("audio"))play(j,0);else read(j);});act.setTextSize(17);act.setTextColor(0xFFFFFFFF);bgStroke(act,ACC,999,ACC);top.addView(act,new LinearLayout.LayoutParams(dp(48),dp(48)));
  Button pairB=btn("⇄",v->{if(linked(j)!=null)switchSide(j);else linkPick(j);});pairB.setContentDescription(linked(j)!=null?"Paired — switch side":"Pair with "+(j.optString("kind").equals("audio")?"e-book":"audiobook"));pairB.setTextSize(16);top.addView(pairB,new LinearLayout.LayoutParams(dp(42),dp(48)));
  Button menu=btn("⋯",v->itemMenu(j));top.addView(menu,new LinearLayout.LayoutParams(dp(42),dp(48)));
  c.addView(top);
  c.setOnClickListener(v->{int w=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);if(w>=900){selected=j;tabViewCache.clear();render();}else if(j.optString("kind").equals("audio"))play(j,0);else read(j);});
  c.setOnLongClickListener(v->{itemMenu(j);return true;});return c;}
 void placeholderCover(ImageView iv,JSONObject j){iv.setImageDrawable(null);iv.setBackgroundColor(0xFF0E3A3A);iv.setContentDescription(j.optString("title"));}
void itemMenu(JSONObject j){if(j.optString("kind").equals("audio"))preResolve(j);List<String> opts=new ArrayList<>(Arrays.asList("Find better metadata match","🖼️ Choose cover image","📚 Add to / Edit series"));if(j.optString("kind").equals("audio"))opts.add("📑 Manage chapters");opts.addAll(Arrays.asList("＋ Queue","⬇ Download offline",linked(j)!=null?"⇄ Switch side":"⇄ Pair with "+(j.optString("kind").equals("audio")?"E-Book":"Audiobook"),"Edit title/author","📚 Tracking: status & rating","Hardcover / Goodreads",linked(j)!=null?"Change / Unlink paired book":"Link to other side manually","✓ Mark as finished","↺ Reset progress","Remove from library"));
 new AlertDialog.Builder(this).setTitle(j.optString("title")).setItems(opts.toArray(new String[0]),(d,w)->{String o=opts.get(w);
  if(o.startsWith("Find better"))match(j,true);else if(o.contains("Choose cover"))chooseCover(j);else if(o.contains("Edit series"))editSeries(j);else if(o.contains("Manage chapters"))manageChapters(j);else if(o.contains("Queue")){try{j.put("queued",System.currentTimeMillis());save();toast("Queued");}catch(Exception e){}}else if(o.contains("Download"))download(j);else if(o.contains("Switch side")||o.contains("Pair with"))switchSide(j);else if(o.startsWith("Edit title"))editItem(j);else if(o.contains("Tracking"))tracking(j);else if(o.contains("Hardcover")){String qq=esc(j.optString("title")+" "+j.optString("author"));new AlertDialog.Builder(this).setTitle("Track elsewhere").setItems(new String[]{"Hardcover","Goodreads"},(x,y)->open(y==0?"https://hardcover.app/search?q="+qq:"https://www.goodreads.com/search?q="+qq)).show();}else if(o.startsWith("Change / Unlink")){new AlertDialog.Builder(this).setTitle("⇄ Paired book").setItems(new String[]{"Change paired book…","Unlink paired book"},(x,y)->{if(y==0)linkPick(j);else{JSONObject o2=linked(j);try{if(o2!=null)o2.put("link","");j.put("link","");save();tabViewCache.clear();nowViewCache=null;render();toast("⇄ Unlinked");}catch(Exception e){}}}).show();}else if(o.startsWith("Link"))linkPick(j);else if(o.contains("Mark as finished")){try{j.put("status","Finished");j.put("frac",1);save();tabViewCache.clear();render();toast("✓ Finished");}catch(Exception e){}}else if(o.contains("Reset progress")){try{j.put("status","");j.put("frac",0);j.put("pos",0);j.put("track",0);save();tabViewCache.clear();render();toast("Progress reset");}catch(Exception e){}}else{JSONArray n=new JSONArray();for(int i=0;i<items.length();i++)if(items.optJSONObject(i)!=j)n.put(items.optJSONObject(i));items=n;save();tabViewCache.clear();render();}}).show();}
 void tracking(JSONObject j){String[] st={"Want to read/listen","Reading/listening","Finished","Paused"};String[] stars={"☆☆☆☆☆","★☆☆☆☆","★★☆☆☆","★★★☆☆","★★★★☆","★★★★★"};
  new AlertDialog.Builder(this).setTitle("📚 Tracking — "+j.optString("title")).setItems(st,(d,w)->{try{j.put("status",st[w]);save();render();
   new AlertDialog.Builder(this).setTitle("Your rating").setItems(stars,(x,y)->{try{j.put("rating",y);save();render();toast("Saved ★");}catch(Exception e){}}).show();}catch(Exception e){}}).show();}
 void editItem(JSONObject j){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);EditText t=new EditText(this);t.setText(j.optString("title"));EditText a=new EditText(this);a.setText(j.optString("author"));l.addView(t);l.addView(a);
  new AlertDialog.Builder(this).setTitle("Edit").setView(l).setPositiveButton("Save",(d,w)->{try{j.put("title",t.getText().toString());j.put("author",a.getText().toString());save();render();}catch(Exception e){}}).setNegativeButton("Cancel",null).show();}
 String pairNorm(String s){String x=cleanName(s==null?"":s);x=x.replaceAll("(?i)\\s+by\\s+.+$","");x=x.split("[:\\-–—]")[0];x=x.replaceAll("(?i)\\((unabridged|audiobook|kindle edition|paperback|hardcover)[^)]*\\)"," ");return norm(x).replaceAll("\\b(unabridged|audiobook|edition|novel)\\b"," ").replaceAll(" +"," ").trim();}
 int pairScore(JSONObject a,JSONObject b){int t=confidence(pairNorm(a.optString("title")),pairNorm(b.optString("title")));if(pairNorm(a.optString("title")).equals(pairNorm(b.optString("title")))&&!pairNorm(a.optString("title")).isEmpty())t=100;
  String aa=a.optString("author"),ba=b.optString("author");if(aa.isEmpty()||ba.isEmpty())return t;int au=confidence(primaryAuthor(aa),primaryAuthor(ba));return t>=95&&au>=50?100:(t*2+au)/3;}
 JSONObject linked(JSONObject j){String id=j.optString("link");if(id.isEmpty())return null;for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);if(o!=null&&id.equals(o.optString("id"))&&!o.optString("kind").equals(j.optString("kind")))return o;}return null;}
 void autoPairAll(){try{boolean changed=false;
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;JSONObject o=linked(j);if(o!=null&&pairScore(j,o)<70&&!j.optBoolean("linkManual")){j.put("link","");if(j.optString("id").equals(o.optString("link")))o.put("link","");changed=true;}}
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null||!j.optString("link").isEmpty())continue;JSONObject best=null;int bs=0,second=0;
   for(int k=0;k<items.length();k++){JSONObject o=items.optJSONObject(k);if(o==null||o.optString("kind").equals(j.optString("kind"))||!o.optString("link").isEmpty())continue;int sc=pairScore(j,o);if(sc>bs){second=bs;bs=sc;best=o;}else if(sc>second)second=sc;}
   if(best!=null&&bs>=98&&bs-second>=5&&!j.optString("author").isEmpty()&&!best.optString("author").isEmpty()&&confidence(primaryAuthor(j.optString("author")),primaryAuthor(best.optString("author")))>=80){j.put("link",best.optString("id"));best.put("link",j.optString("id"));changed=true;}}
  if(changed)save();}catch(Exception e){}}
 String norm(String s){return s.toLowerCase().replaceAll("[^a-z0-9 ]"," ").replaceAll("\\b(the|a|an|unabridged|audiobook|epub)\\b"," ").replaceAll(" +"," ").trim();}
 void linkPick(JSONObject j){List<JSONObject>o=new ArrayList<>();for(int i=0;i<items.length();i++){JSONObject x=items.optJSONObject(i);if(x!=null&&!x.optString("kind").equals(j.optString("kind")))o.add(x);}
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);EditText q=new EditText(this);q.setHint("Search "+(j.optString("kind").equals("audio")?"books":"audiobooks")+" to pair…");l.addView(q);
  ListView lv=new ListView(this);l.addView(lv,new LinearLayout.LayoutParams(-1,dp(360)));
  o.sort((a,b)->pairScore(j,b)-pairScore(j,a));List<JSONObject> shown=new ArrayList<>(o);
  Runnable refresh=()->{shown.clear();String f=q.getText().toString().toLowerCase();for(JSONObject x:o)if(f.isEmpty()||(x.optString("title")+" "+x.optString("author")).toLowerCase().contains(f))shown.add(x);
   String[] n=new String[Math.max(1,shown.size())];if(shown.isEmpty())n[0]="No opposite-side items yet — add a source for the other side first";for(int i=0;i<shown.size();i++)n[i]=(pairScore(j,shown.get(i))>=70?"★ Suggested ("+pairScore(j,shown.get(i))+"%): ":"")+shown.get(i).optString("title")+" — "+shown.get(i).optString("author")+" ("+shown.get(i).optString("library")+")";
   lv.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,n));};
  q.addTextChangedListener(new TextWatcher(){public void afterTextChanged(Editable e){refresh.run();}public void beforeTextChanged(CharSequence a,int b,int c,int d){}public void onTextChanged(CharSequence a,int b,int c,int d){}});
  refresh.run();
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("⇄ Pair with "+(j.optString("kind").equals("audio")?"E-Book":"Audiobook")).setView(l).setNegativeButton("Cancel",null).create();
  lv.setOnItemClickListener((a,v,w,id)->{if(w<shown.size()){try{j.put("link",shown.get(w).optString("id"));j.put("linkManual",true);shown.get(w).put("link",j.optString("id"));shown.get(w).put("linkManual",true);save();toast("⇄ Paired with "+shown.get(w).optString("title"));tabViewCache.clear();dlg.dismiss();render();}catch(Exception e){}}});
  dlg.show();}
 int chapterCount(JSONObject j){JSONArray tr=j.optJSONArray("tracks");JSONArray ch=j.optJSONArray("chapters");
  if(j.optString("kind").equals("audio"))return tr!=null&&tr.length()>1?tr.length():ch!=null?ch.length():0;
  return j.optInt("readerChapterCount",0);}
 int chapterNumberFromName(String name){if(name==null)return -1;java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)\\b(?:chapter|part|book)\\s+(\\d+|[ivxlcdm]+)\\b").matcher(name);if(!m.find())return -1;String v=m.group(1);try{return Integer.parseInt(v);}catch(Exception e){return roman(v);}}
 int roman(String v){Map<Character,Integer> m=new HashMap<>();m.put('i',1);m.put('v',5);m.put('x',10);m.put('l',50);m.put('c',100);m.put('d',500);m.put('m',1000);int out=0,prev=0;String x=v.toLowerCase();for(int i=x.length()-1;i>=0;i--){int n=m.getOrDefault(x.charAt(i),0);out+=n<prev?-n:n;prev=Math.max(prev,n);}return out;}
 void switchSide(JSONObject j){JSONObject o=linked(j);if(o==null){toast("No matching other side yet — pick its pair");linkPick(j);return;}
  double frac=j.optDouble("frac",0);int srcChap=-1;double within=0;int srcCount=chapterCount(j);
  if(j.optString("kind").equals("books")){srcChap=j.optInt("readerChapter",-1);within=j.optDouble("readerWithin",0);if(srcCount>0&&srcChap>=0)frac=(srcChap+within)/srcCount;}
  else{JSONArray tr=j.optJSONArray("tracks");JSONArray ch=j.optJSONArray("chapters");
   if(tr!=null&&tr.length()>1){srcChap=playing==j&&PlaybackService.instance!=null?PlaybackService.instance.track:j.optInt("track",0);long dur=playing==j&&PlaybackService.instance!=null?PlaybackService.instance.duration():j.optLong("dur");long pos=playing==j&&PlaybackService.instance!=null?PlaybackService.instance.position():j.optLong("pos");within=dur>0?(double)pos/dur:0;frac=(srcChap+within)/tr.length();}
   else if(ch!=null&&ch.length()>0){long pos=playing==j&&PlaybackService.instance!=null?PlaybackService.instance.position():j.optLong("pos");srcChap=0;for(int i=0;i<ch.length();i++)if(pos>=ch.optJSONObject(i).optLong("startMs"))srcChap=i;long st=ch.optJSONObject(srcChap).optLong("startMs"),en=srcChap+1<ch.length()?ch.optJSONObject(srcChap+1).optLong("startMs"):j.optLong("dur");within=en>st?(double)(pos-st)/(en-st):0;if(j.optLong("dur")>0)frac=(double)pos/j.optLong("dur");}}
  int tgtCount=chapterCount(o);int tgtChap=-1;double tgtFrac=Math.max(0,Math.min(1,frac));
  // Prefer same named/numbered chapter, then proportional chapter, then overall %.
  String srcChapName=j.optString("readerChapterName");
  if(j.optString("kind").equals("audio")){JSONArray tr=j.optJSONArray("tracks");JSONArray ch=j.optJSONArray("chapters");if(tr!=null&&tr.length()>1&&srcChap>=0&&srcChap<tr.length())srcChapName=tr.optJSONObject(srcChap).optString("name");else if(ch!=null&&srcChap>=0&&srcChap<ch.length())srcChapName=ch.optJSONObject(srcChap).optString("name");}
  int srcNum=chapterNumberFromName(srcChapName);
  if(tgtCount>0&&srcNum>0){JSONArray tr=o.optJSONArray("tracks");JSONArray ch=o.optJSONArray("chapters");
   for(int i=0;i<tgtCount;i++){String nm="";if(o.optString("kind").equals("audio")&&tr!=null&&tr.length()>1)nm=tr.optJSONObject(i).optString("name");else if(o.optString("kind").equals("audio")&&ch!=null)nm=ch.optJSONObject(i).optString("name");
    if(chapterNumberFromName(nm)==srcNum){tgtChap=i;break;}}}
  if(tgtChap<0&&tgtCount>0&&srcCount>0&&srcChap>=0){double ratio=(double)tgtCount/srcCount;if(ratio>=0.4&&ratio<=2.5)tgtChap=Math.max(0,Math.min(tgtCount-1,(int)Math.round(srcChap*ratio)));}
  if(tgtChap>=0)tgtFrac=(tgtChap+Math.max(0,Math.min(1,within)))/tgtCount;
  final double ff=tgtFrac;final int tc=tgtChap;final double wth=within;
  try{if(j.optString("kind").equals("audio")&&playing==j&&PlaybackService.instance!=null){j.put("pos",PlaybackService.instance.position());j.put("track",PlaybackService.instance.track);j.put("dur",PlaybackService.instance.duration());}
   o.put("frac",ff);
   if(o.optString("kind").equals("books")&&tc>=0){o.put("readerChapter",tc);o.put("readerWithin",wth);o.put("readerPage",-1);}
   if(o.optString("kind").equals("audio")){JSONArray tr=o.optJSONArray("tracks");JSONArray ch=o.optJSONArray("chapters");
    if(tr!=null&&tr.length()>1&&tc>=0){o.put("track",tc);o.put("pos",0);}
    else if(ch!=null&&ch.length()>0&&tc>=0){long st=ch.optJSONObject(tc).optLong("startMs"),en=tc+1<ch.length()?ch.optJSONObject(tc+1).optLong("startMs"):o.optLong("dur");o.put("pos",st+(en>st?(long)(wth*(en-st)):0));o.put("track",0);}}
   save();if(readerDlg!=null&&readerDlg.isShowing())readerDlg.dismiss();
   if(PlaybackService.instance!=null)PlaybackService.instance.error="";miniSub.setText("");
   String banner="⇄ Resumed from "+(j.optString("kind").equals("books")?"E-Book":"Audiobook")+" · "+Math.round(ff*100)+"%"+(tc>=0?" (Chapter "+(tc+1)+")":"");
   toast(banner);
   if(o.optString("kind").equals("audio")){tab="audio";play(o,ff);}else{tab="books";read(o);}render();
  }catch(Exception e){toast("Switch failed: "+e.getMessage());}}
 // ---------- Sources ----------
 void sources(){if(!tab.equals("source"))prevTab=tab;tab="source";render();}
 // ---------- Connections manager ----------
 // connection = {type, library, kind, detail, prefKey, sourceMatch}
 List<String[]> collectConnections(){
  List<String[]> out=new ArrayList<>();
  for(Map.Entry<String,?> e:sp.getAll().entrySet()){
   String k=e.getKey();if(!(e.getValue() instanceof String))continue;String val=(String)e.getValue();
   if(k.startsWith("tree_")){String[] parts=k.substring(5).split("\\|",2);String kind=parts[0],lib=parts.length>1?parts[1]:"My Library";
    String type=val.contains("com.google.android.apps.docs")||val.toLowerCase().contains("drive")?"Google Drive folder":"Local folder";
    out.add(new String[]{"tree",lib,kind,type+" • "+folderLabel(val),k,"Local/Drive folder"});}
   else if(k.startsWith("dav_folder_")){String lib=k.substring(11);
    out.add(new String[]{"premiumize",lib,sp.getString("dav_kind_"+lib,""),"Premiumize • "+friendlyFolder(val),k,"Premiumize"});}
   else if(k.startsWith("drive_folder_")){String lib=k.substring(13);
    out.add(new String[]{"driveapi",lib,sp.getString("drive_kind_"+lib,""),"Google Drive (API) • Selected folder",k,"Google Drive"});}
  }
  // items-only sources (picked files, or libraries with no saved connection)
  Set<String> seen=new HashSet<>();
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;
   String lib=j.optString("library","My Library"),src=j.optString("source"),kind=j.optString("kind");
   boolean represented=false;
   for(String[] c:out)if(c[1].equals(lib)&&(src.contains(c[5])||c[5].contains(src)))represented=true;
   if(represented&&!src.contains("picked"))continue;
   String key=lib+"|"+src+"|"+kind;if(seen.contains(key))continue;seen.add(key);
   out.add(new String[]{"items",lib,kind,src.isEmpty()?"Imported files":src,"",src});}
   List<String[]> merged=new ArrayList<>();for(String[] c:out){String[] m=null;for(String[] x:merged)if(x[0].equals(c[0])&&x[1].equals(c[1])&&x[3].equals(c[3]))m=x;if(m==null)merged.add(c);else if(!m[2].equals(c[2]))m[2]="";}
   merged.sort((a,b)->(a[1]+a[3]).compareToIgnoreCase(b[1]+b[3]));return merged;
 }
 String friendlyFolder(String v){if(v==null||v.isEmpty())return "Selected folder";String x=v.replace("pm:","").trim();if(x.length()>28||x.contains("=")||(!x.contains(" ")&&x.matches("[A-Za-z0-9_\\-]{16,}")))return "Selected folder";return x;}
 String folderLabel(String uri){try{String d=Uri.decode(uri);if(d.contains("acc=")||d.contains("encoded=")||d.contains("doc="))return "Selected folder";int i=d.lastIndexOf('/');String last=i>=0?d.substring(i+1):d;if(last.contains(":"))last=last.substring(last.lastIndexOf(':')+1);return friendlyFolder(last);}catch(Exception e){return "Selected folder";}}
 int connectionCount(String[] c){int n=0;for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);
  if(j!=null&&j.optString("library","My Library").equals(c[1])&&(c[2].isEmpty()||j.optString("kind").equals(c[2]))
   &&(c[0].equals("items")?j.optString("source").equals(c[5]):j.optString("source").contains(c[5])))n++;}return n;}
 void renderConnections(){
  List<String[]> conns=collectConnections();
  if(conns.isEmpty()){content.addView(tv("No connections yet — add your first folder below.",13,MUT,false));return;}
  for(String[] c:conns){
   LinearLayout card=card();
   String icon=c[0].equals("premiumize")?"☁":c[3].contains("Drive")?"☁":"📁";
   card.addView(tv(icon+" "+c[1],16,INK,true));
   String kindLabel=c[2].equals("audio")?"Audiobooks":c[2].equals("books")?"Books":"Books + audiobooks";
   card.addView(tv(c[3]+"\n"+kindLabel+" • "+connectionCount(c)+" item(s) in library",13,MUT,false));
   LinearLayout r=new LinearLayout(this);
   r.addView(btn("✏ Modify",v->modifyConnection(c)),new LinearLayout.LayoutParams(0,dp(46),1));
   r.addView(btn("↻ Rescan",v->rescanConnection(c)),new LinearLayout.LayoutParams(0,dp(46),1));
   Button rm=btn("🗑 Remove",v->removeConnectionDialog(c));rm.setTextColor(0xFFFF6B6B);
   r.addView(rm,new LinearLayout.LayoutParams(0,dp(46),1));
   card.addView(r);content.addView(card);
  }
 }
 void renameLibrary(String oldName,String newName){
  if(newName==null||newName.trim().isEmpty()||newName.equals(oldName))return;newName=newName.trim();
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optString("library","My Library").equals(oldName))try{j.put("library",newName);}catch(Exception e){}}
  try{JSONArray a=new JSONArray(sp.getString("profiles","[]"));JSONArray b=new JSONArray();boolean has=false;
   for(int i=0;i<a.length();i++){String x=a.optString(i).equals(oldName)?newName:a.optString(i);if(x.equals(newName))has=true;b.put(x);}
   if(!has)b.put(newName);sp.edit().putString("profiles",b.toString()).apply();}catch(Exception e){}
  SharedPreferences.Editor ed=sp.edit();
  for(Map.Entry<String,?> e:new HashMap<>(sp.getAll()).entrySet()){
   String k=e.getKey();
   if(k.startsWith("tree_")&&k.endsWith("|"+oldName)){ed.putString(k.substring(0,k.length()-oldName.length())+newName,String.valueOf(e.getValue()));ed.remove(k);}
   else if((k.startsWith("dav_folder_")||k.startsWith("dav_kind_")||k.startsWith("dav_addr_")||k.startsWith("drive_folder_")||k.startsWith("drive_kind_"))&&k.endsWith(oldName)){
    ed.putString(k.substring(0,k.length()-oldName.length())+newName,String.valueOf(e.getValue()));ed.remove(k);}
  }
  if(sp.getString("profile","").equals(oldName))ed.putString("profile",newName);
  if(sp.getString("src_lib","").equals(oldName))ed.putString("src_lib",newName);
  ed.apply();save();tabViewCache.clear();
 }
 void modifyConnection(String[] c){
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(18),dp(8),dp(18),dp(8));l.setBackgroundColor(BG);
  l.addView(tv(c[3],13,MUT,false));
  EditText lib=field(l,"Library name",c[1],false);
  EditText detail=null,user=null,key=null;
  if(c[0].equals("premiumize")){
   detail=field(l,"Premiumize folder (path or pm:folder-id)",sp.getString(c[4],"/"),false);
   user=field(l,"Username / Customer ID",sp.getString("dav_user",""),false);
   l.addView(tv("Password / PIN isn't stored here — reconnect below to change it or browse folders.",12,MUT,false));
  }else if(c[0].equals("driveapi")){
   detail=field(l,"Drive folder ID",sp.getString(c[4],""),false);
   key=field(l,"Google API key (masked)",sp.getString("drive_key",""),true);
  }else if(c[0].equals("tree")){
   l.addView(tv("Folder: "+folderLabel(sp.getString(c[4],"")),13,INK,false));
  }
  Spinner kind=new Spinner(this);kind.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Books","Audiobooks"}));
  kind.setSelection(c[2].equals("audio")?1:0);l.addView(kind);
  final EditText fDetail=detail,fUser=user,fKey=key;
  AlertDialog[] dlg=new AlertDialog[1];
  Runnable saveIt=()->{
   String newLib=lib.getText().toString().trim().isEmpty()?c[1]:lib.getText().toString().trim();
   String newKind=kind.getSelectedItemPosition()==0?"books":"audio";
   renameLibrary(c[1],newLib);
   SharedPreferences.Editor ed=sp.edit();
   if(c[0].equals("tree")){
    String oldKey="tree_"+c[2]+"|"+c[1],newKey="tree_"+newKind+"|"+newLib;
    String val=sp.getString(newKey,sp.getString(oldKey,""));
    if(!val.isEmpty())ed.putString(newKey,val);if(!newKey.equals(oldKey))ed.remove(oldKey);
   }else if(c[0].equals("premiumize")){
    ed.putString("dav_folder_"+newLib,fDetail.getText().toString().trim());
    ed.putString("dav_kind_"+newLib,newKind);ed.putString("dav_user",fUser.getText().toString().trim());
    ed.putString("src_lib",newLib);
   }else if(c[0].equals("driveapi")){
    ed.putString("drive_folder_"+newLib,fDetail.getText().toString().trim());
    ed.putString("drive_kind_"+newLib,newKind);ed.putString("drive_key",fKey.getText().toString().trim());
    ed.putString("src_lib",newLib);
   }
   ed.apply();tabViewCache.clear();toast("Connection updated ✓");render();
  };
  l.addView(btn("💾 Save changes",v->{saveIt.run();if(dlg[0]!=null)dlg[0].dismiss();}));
  if(c[0].equals("tree"))l.addView(btn("📁 Re-pick folder (Phone / Drive)",v->{
   saveIt.run();pendingLibrary=lib.getText().toString().trim().isEmpty()?c[1]:lib.getText().toString().trim();
   pickKind=kind.getSelectedItemPosition()==0?0:1;pendingReplaceKey="tree_"+(pickKind==0?"books":"audio")+"|"+pendingLibrary;
   if(dlg[0]!=null)dlg[0].dismiss();pickFolderDirect();}));
  if(c[0].equals("premiumize"))l.addView(btn("☁ Reconnect / browse Premiumize folders",v->{
   saveIt.run();sp.edit().putString("src_lib",lib.getText().toString().trim()).apply();
   pmPrefillFolder=fDetail.getText().toString().trim();prevTab=kind.getSelectedItemPosition()==0?"books":"audio";
   if(dlg[0]!=null)dlg[0].dismiss();webdavForm();}));
  if(c[0].equals("driveapi"))l.addView(btn("↻ Save & rescan Drive folder",v->{
   saveIt.run();if(dlg[0]!=null)dlg[0].dismiss();
   String[] nc={"driveapi",lib.getText().toString().trim(),kind.getSelectedItemPosition()==0?"books":"audio","","drive_folder_"+lib.getText().toString().trim(),"Google Drive"};
   rescanConnection(nc);}));
  Button rm=btn("🗑 Remove this connection…",v->{if(dlg[0]!=null)dlg[0].dismiss();removeConnectionDialog(c);});
  rm.setTextColor(0xFFFF6B6B);l.addView(rm);
  ScrollView sv=new ScrollView(this);sv.addView(l);
  dlg[0]=new AlertDialog.Builder(this).setTitle("Modify connection").setView(sv).setNegativeButton("Close",null).create();
  dlg[0].show();
 }
 void removeConnectionDialog(String[] c){
  int n=connectionCount(c);
  new AlertDialog.Builder(this).setTitle("Remove connection?")
   .setMessage(c[1]+" — "+c[3]+"\n\nRemove connection only keeps the "+n+" item(s) already in your library (they may stop streaming if the folder/key is gone).\n\nRemove + items also deletes those item(s) from BookSwitch. Your actual files in Premiumize/Drive/local storage are never touched.")
   .setPositiveButton("Remove connection only",(d,w)->removeConnection(c,false))
   .setNeutralButton("Remove + "+n+" item(s)",(d,w)->removeConnection(c,true))
   .setNegativeButton("Cancel",null).show();
 }
 void removeConnection(String[] c,boolean deleteItems){
  SharedPreferences.Editor ed=sp.edit();
  if(!c[4].isEmpty()){
   if(c[0].equals("tree")){try{getContentResolver().releasePersistableUriPermission(Uri.parse(sp.getString(c[4],"")),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}}
   ed.remove(c[4]);
   if(c[0].equals("premiumize")){ed.remove("dav_kind_"+c[1]);ed.remove("dav_addr_"+c[1]);}
   if(c[0].equals("driveapi"))ed.remove("drive_kind_"+c[1]);
  }
  ed.apply();
  if(deleteItems){
   JSONArray keep=new JSONArray();
   for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;
    boolean match=j.optString("library","My Library").equals(c[1])&&(c[2].isEmpty()||j.optString("kind").equals(c[2]))
     &&(c[0].equals("items")?j.optString("source").equals(c[5]):j.optString("source").contains(c[5]));
    if(!match)keep.put(j);}
   items=keep;selected=null;save();
  }
  // tidy profile if library now empty and unconnected
  boolean still=false;for(String[] x:collectConnections())if(x[1].equals(c[1]))still=true;
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optString("library","My Library").equals(c[1]))still=true;}
  if(!still){
   try{JSONArray a=new JSONArray(sp.getString("profiles","[]"));JSONArray b=new JSONArray();
    for(int i=0;i<a.length();i++)if(!a.optString(i).equals(c[1]))b.put(a.optString(i));
    sp.edit().putString("profiles",b.toString()).apply();}catch(Exception e){}
   if(sp.getString("profile","").equals(c[1]))sp.edit().putString("profile","All libraries").apply();
  }
  tabViewCache.clear();toast("Connection removed ✓");render();
 }
 void rescanConnection(String[] c){
  String kind=c[2].isEmpty()?(prevTab.equals("books")?"books":"audio"):c[2];
  currentLibrary=c[1];
  if(c[0].equals("tree")){
   String uri=sp.getString(c[4],"");if(uri.isEmpty()){toast("Folder link missing — Modify → Re-pick folder");return;}
   beginScan("Rescanning "+c[1],kind);
   scanEx.execute(()->{scanTree(Uri.parse(uri),kind);h.post(()->endScan(kind,"Rescan done ✓"));});
  }else if(c[0].equals("driveapi")){
   String fid=sp.getString(c[4],""),key=sp.getString("drive_key","");
   if(fid.isEmpty()||key.isEmpty()){toast("Drive folder/key missing — Modify to add them");return;}
   beginScan("Rescanning "+c[1],kind);
   scanEx.execute(()->{try{driveWalk(fid,key,kind,0);h.post(()->endScan(kind,"Drive rescan done ✓"));}
    catch(Exception e){h.post(()->{scanning=false;if(scanBanner!=null)scanBanner.setVisibility(View.GONE);toast("Drive failed: "+e.getMessage());});}});
  }else if(c[0].equals("premiumize")){
   String folder=sp.getString(c[4],"/"),auth="";
   for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);
    if(j!=null&&j.optString("library","My Library").equals(c[1])&&j.optString("source").contains("Premiumize")&&!j.optString("auth").isEmpty()){auth=j.optString("auth");break;}}
   String pass=auth.startsWith("pm:")?auth.substring(3):"";
   if(pass.isEmpty()&&auth.startsWith("Basic ")){try{String dec=new String(Base64.decode(auth.substring(6),Base64.DEFAULT),StandardCharsets.UTF_8);
     int ci=dec.indexOf(':');if(ci>=0)pass=dec.substring(ci+1);}catch(Exception e){}}
   if(pass.isEmpty()){toast("Premiumize key not saved — Modify → Reconnect");return;}
   String addr=sp.getString("dav_addr_"+c[1],"https://webdav.premiumize.me"),user=sp.getString("dav_user",""),pw=pass;
   beginScan("Rescanning "+c[1],kind);
   scanEx.execute(()->{try{davWalk(addr.replaceAll("/+$",""),folder,user,pw,kind,0);h.post(()->endScan(kind,"Premiumize rescan done ✓"));}
    catch(Exception e){h.post(()->{scanning=false;if(scanBanner!=null)scanBanner.setVisibility(View.GONE);toast("Premiumize failed: "+e.getMessage());});}});
  }else{
   toast("Picked files can't rescan — add the folder as a source to keep it updated");
  }
 }
 void renderSource(){content.addView(section("🔌 Your connections"));renderConnections();content.addView(section("Add a source"));
  content.addView(tv("Name a library profile, choose what it holds, then connect ONE folder only — so separate family libraries never mix. Cloud copy in Premiumize/Drive = backup, never lost.",13,MUT,false));
  EditText lib=new EditText(this);lib.setHint("Library name e.g. My Audiobooks / Kids' Books / My Ebooks");lib.setText(prevTab.equals("books")?"My Books":sp.getString("src_lib","My Audiobooks"));lib.setTextColor(INK);lib.setHintTextColor(MUT);content.addView(lib);
  Spinner kind=new Spinner(this);kind.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Audiobooks","Books"}));kind.setSelection(prevTab.equals("books")?1:0);content.addView(kind);content.addView(tv("Files auto-classify by type: EPUB/PDF/TXT → Books, MP3/M4B/M4A/FLAC/OGG → Audiobooks, whatever you pick here.",12,MUT,false));
  java.util.function.Supplier<String> name=()->{String n=lib.getText().toString().trim();if(n.isEmpty())n="My Library";sp.edit().putString("src_lib",n).apply();addProfile(n);currentLibrary=n;pendingLibrary=n;pickKind=kind.getSelectedItemPosition()==0?1:0;return n;};
  content.addView(btn("☁ Premiumize — folder browser",v->{name.get();webdavForm();}));
  Button folderBtn=btn("📁 Pick Folder (Phone Storage or Google Drive)",v->{name.get();pickFolderDirect();});folderBtn.setTextColor(0xFFFFFFFF);bgStroke(folderBtn,ACC,999,ACC);folderBtn.setTextSize(15);content.addView(folderBtn);
  content.addView(tv("Tap the top-left menu (☰) in the picker to switch between Phone Storage and Google Drive, open your folder, and tap Use This Folder. One folder only — family libraries stay separate.",12,MUT,false));
  content.addView(btn("📄 Pick Individual Files (Phone / Google Drive)",v->{name.get();pickDriveFiles();}));
  content.addView(tv("Multi-select files (Select all in a Drive folder works too). Numbered audio chapters import as one audiobook. Android blocks top-level Books/Download folders — pick a subfolder inside, or use Pick Individual Files.",12,MUT,false));
  content.addView(btn(advancedSrc?"▾ Advanced Drive options":"▸ Advanced Drive options (API key)",v->{advancedSrc=!advancedSrc;render();}));
  if(advancedSrc){content.addView(btn("☁ Google Drive advanced (folder ID + API key)",v->{name.get();driveForm();}));
  content.addView(btn("☁ Google Drive — in-app folder browser (API key)",v->{name.get();if(sp.getString("drive_key","").trim().isEmpty())driveSetup();else driveBrowserForm();}));}
  content.addView(btn("📖 Premiumize tutorial",v->premiumizeTutorial()));
  content.addView(btn("🧲 Premiumize cloud download / magnet help",v->premiumizeHelp()));
  content.addView(tv("Reader formats: EPUB, PDF, TXT, MOBI/AZW3 (DRM-free), FB2, HTML, RTF, DOCX. DRM-encrypted Kindle books and HUFF-compressed MOBI can\u2019t be opened — use a DRM-free copy/EPUB.",12,MUT,false));
  content.addView(tv("Existing libraries: "+libraryNames(),13,MUT,false));
  content.addView(btn("👤 Switch library profile",v->profilePick()));
  content.addView(btn("↻ Rescan all libraries",v->rescan()));}
 String libraryNames(){Set<String> libs=allProfiles();return libs.isEmpty()?"none yet — add your first above":String.join(", ",libs);}
 void pickFolderDirect(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  try{i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:"));}catch(Exception e){}
  startActivityForResult(i,10);}
 void pickDriveFiles(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");
  i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/epub+zip","application/pdf","text/plain","text/html","application/rtf","text/rtf","application/vnd.openxmlformats-officedocument.wordprocessingml.document","application/x-fictionbook+xml","application/x-mobipocket-ebook","application/octet-stream","audio/*"});
  i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addCategory(Intent.CATEGORY_OPENABLE);
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,11);}
 void pickLocalFiles(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/epub+zip","application/pdf","text/plain","text/html","application/rtf","text/rtf","application/vnd.openxmlformats-officedocument.wordprocessingml.document","application/x-fictionbook+xml","application/x-mobipocket-ebook","application/octet-stream","audio/*"});i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:"));}catch(Exception e){}startActivityForResult(i,11);}

 String displayName(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception e){}
  String p=u.getLastPathSegment();return p==null?"Book":p.substring(p.lastIndexOf('/')+1);}
 void importPickedFiles(List<Uri> uris){int audio=0,numbered=0;for(Uri u:uris){String n=displayName(u);if("audio".equals(kindFromName(n))){audio++;if(cleanName(n).matches("^\\d+.*"))numbered++;}}
  boolean groupAudio=audio>1&&numbered>=Math.max(2,audio/2);
  String gk="picked:"+System.currentTimeMillis(),gn="Picked audiobook";
  // derive a title from the common prefix of chapter names (numbers stripped)
  java.util.List<String> stems=new ArrayList<>();for(Uri u:uris){String n=cleanName(displayName(u)).replaceAll("^\\d+[\\s\\-\\.]+","");if("audio".equals(kindFromName(displayName(u))))stems.add(n);}
  if(!stems.isEmpty()){String[] w0=stems.get(0).split(" ");int keep=w0.length;
   for(String st:stems){String[] w=st.split(" ");int k=0;while(k<keep&&k<w.length&&w[k].equalsIgnoreCase(w0[k]))k++;keep=k;}
   if(keep>=2)gn=String.join(" ",java.util.Arrays.copyOf(w0,keep)).replaceAll("[\\-\\s]+$","");}
  Set<String> audioStems=new HashSet<>();for(Uri u:uris){String n=displayName(u);if("audio".equals(kindFromName(n)))audioStems.add(cleanName(n));}
  for(Uri u:uris){String n=displayName(u);String k=kindFromName(n);if(k==null)continue;
   if(k.equals("books")&&isAudioInfoNote(n,groupAudio?gn:null,audio>0,audioStems)){noteInfo(groupAudio?gk:null,u.toString(),n,"");continue;}
   if(k.equals("audio")&&groupAudio)addItem(k,n,u.toString(),"Google Drive / picked files","",gn,gk);
   else addItem(k,n,u.toString(),"Google Drive / picked files","");}}
 void premiumizeTutorial(){new AlertDialog.Builder(this).setTitle("Premiumize WebDAV tutorial").setMessage("1) premiumize.me sign in. 2) Account: note Customer ID and WebDAV password/PIN. 3) Address https://webdav.premiumize.me Username=Customer ID. 4) Browse folders, open ONE folder, Use this folder, Connect & scan. 5) Repeat with different library name for another family member — kept separate.").setPositiveButton("Got it",null).show();}
 void renderDiscover(){content.addView(section("✨ Discover"));
  content.addView(tv("Recommendations from your interests, reading and listening habits, and wishlist. Tap a pick to add it to your wishlist.",13,MUT,false));
  content.addView(btn("✨ Get my recommendations",v->discover()));
  content.addView(btn("⭐ Open wishlist",v->{tab="wish";render();}));
  if(discLoading){LinearLayout lc=card();lc.addView(new ProgressBar(this));lc.addView(tv("Finding picks for you…",15,INK,true));content.addView(lc);}
  if(!discStatus.isEmpty())content.addView(tv(discStatus,14,ACC,true));
  for(JSONObject rr:discResults)content.addView(resultCard(rr));
  if(items.length()==0)content.addView(tv("Add a source first and Discover learns from your authors; until then it suggests classics.",14,MUT,false));}
 int pickKind=0; String currentLibrary="My Library"; String pendingLibrary="My Library";
 void pickFolder(){new AlertDialog.Builder(this).setTitle("This folder contains").setItems(new String[]{"Books","Audiobooks"},(d,w)->{pickKind=w;EditText e=new EditText(this);e.setHint(w==0?"e.g. My Books":"e.g. My Audiobooks / Kids' Audiobooks");e.setText(w==0?"My Books":"My Audiobooks");
  new AlertDialog.Builder(this).setTitle("Name this library (kept separate)").setMessage("Each named library is separate — e.g. your audiobooks vs your daughter's, never mixed. Switch with the 👤 button.").setView(e).setPositiveButton("Pick folder",(x,y)->{pendingLibrary=e.getText().toString().trim().isEmpty()?"My Library":e.getText().toString().trim();Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:"));}catch(Exception ex){}startActivityForResult(i,10);}).show();}).show();}
 void profilePick(){List<String>a=new ArrayList<>();a.add("All libraries");a.addAll(allProfiles());String[] labels=new String[a.size()];
  for(int i=0;i<a.size();i++){int b=0,au=0;for(int k=0;k<items.length();k++){JSONObject j=items.optJSONObject(k);if(j!=null&&(i==0||a.get(i).equals(j.optString("library","My Library")))){if(j.optString("kind").equals("books"))b++;else au++;}}labels[i]=a.get(i)+"  ("+b+" books, "+au+" audio)";}
  new AlertDialog.Builder(this).setTitle("Library / profile — separate named libraries").setItems(labels,(d,w)->{sp.edit().putString("profile",a.get(w)).apply();if(tab.equals("source"))tab=prevTab.equals("source")?"books":prevTab;render();}).show();}
 protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(res!=RESULT_OK||data==null)return;Uri u=data.getData();
  if(req==10){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}
   String kind=pickKind==0?"books":"audio";currentLibrary=pendingLibrary;sp.edit().putString("tree_"+kind+"|"+pendingLibrary,u.toString()).apply();pendingReplaceKey="";beginScan("Scanning "+pendingLibrary,kind);scanEx.execute(()->{scanTree(u,kind);h.post(()->endScan(kind,"Scan done ✓"));});}
  if(req==11){List<Uri> picked=new ArrayList<>();if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++)picked.add(data.getClipData().getItemAt(i).getUri());else if(u!=null)picked.add(u);
   for(Uri pu:picked)try{getContentResolver().takePersistableUriPermission(pu,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}
   String kind=pickKind==0?"books":"audio";currentLibrary=pendingLibrary;beginScan("Importing picked files",kind);
   scanEx.execute(()->{importPickedFiles(picked);h.post(()->endScan(kind,"Imported "+picked.size()+" file(s) ✓"));});return;}
  if(req==12&&u!=null&&coverPickItem!=null){try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}
   try{coverPickItem.put("cover",u.toString());save();tabViewCache.clear();nowViewCache=null;render();toast("Cover updated 🖼️");}catch(Exception e){}return;}
  if(req==20){try(OutputStream o=getContentResolver().openOutputStream(u)){o.write(backupJson().getBytes(StandardCharsets.UTF_8));toast("Backup saved");}catch(Exception e){toast("Backup failed");}}
  if(req==22){try(OutputStream o=getContentResolver().openOutputStream(u)){o.write(trackingCsv().getBytes(StandardCharsets.UTF_8));toast("Tracking CSV saved");}catch(Exception e){toast("Export failed");}}
  if(req==23){try(InputStream in=getContentResolver().openInputStream(u)){importCsv(new String(readAll(in),StandardCharsets.UTF_8));toast("Imported to wishlist/tracking");render();}catch(Exception e){toast("Import failed");}}
  if(req==21){try(InputStream in=getContentResolver().openInputStream(u)){restore(new String(readAll(in),StandardCharsets.UTF_8));toast("Restored");render();}catch(Exception e){toast("Restore failed");}}}
 void scanTree(Uri tree,String kind){String rootId=DocumentsContract.getTreeDocumentId(tree);walk(tree,rootId,kind,0,null,null);}
 void walk(Uri tree,String docId,String kind,int depth,String groupName,String groupKey){if(depth>6)return;Uri kids=DocumentsContract.buildChildDocumentsUriUsingTree(tree,docId);
  List<String[]> entries=new ArrayList<>();
  try(Cursor c=getContentResolver().query(kids,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
   while(c!=null&&c.moveToNext())entries.add(new String[]{c.getString(0),c.getString(1),c.getString(2)});}catch(Exception e){}
  boolean hasAudio=false;Set<String> audioStems=new HashSet<>();
  for(String[] e:entries)if("audio".equals(kindFromName(e[1]))){hasAudio=true;audioStems.add(cleanName(e[1]));}
  for(String[] e:entries){String id=e[0],name=e[1],mime=e[2];Uri doc=DocumentsContract.buildDocumentUriUsingTree(tree,id);
   if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime))walk(tree,id,kind,depth+1,depth==0?name:groupName,depth==0?"local:"+id:groupKey);
   else if(isImage(name)){if(groupKey!=null)noteCover(groupKey,doc.toString(),name);else if(kind.equals("audio"))noteCover("root:"+currentLibrary,doc.toString(),name);}
   else if(isAudioInfoNote(name,groupName,hasAudio,audioStems))noteInfo(groupKey,doc.toString(),name,"");
   else if(kind.equals(kindFromName(name)))addItem(kind,name,doc.toString(),"Local/Drive folder","",groupName,groupKey);}}
 boolean isKind(String n,String kind){n=n.toLowerCase();return kind.equals("books")?(n.endsWith(".epub")||n.endsWith(".pdf")||n.endsWith(".txt")||n.endsWith(".md")||n.endsWith(".mobi")||n.endsWith(".azw")||n.endsWith(".azw3")||n.endsWith(".fb2")||n.endsWith(".html")||n.endsWith(".htm")||n.endsWith(".rtf")||n.endsWith(".docx")):(n.endsWith(".mp3")||n.endsWith(".m4a")||n.endsWith(".m4b")||n.endsWith(".ogg")||n.endsWith(".flac")||n.endsWith(".aac"));}
 String cleanName(String file){String b=file.replaceAll("\\.[^.]+$","").replace('_',' ');
  b=b.replaceAll("(?i)\\([^)]*(z-library|z-lib|1lib|oceanofpdf|annas|audiobookbay)[^)]*\\)"," ");
  b=b.replaceAll("(?i)\\[[^]]*(z-library|z-lib|1lib|oceanofpdf)[^]]*\\]"," ");
  b=b.replaceAll("(?i)_?oceanofpdf\\.com_?"," ");
  b=b.replaceAll("\\([^)]{12,}\\)"," ");b=b.replaceAll("\\[[^]]{12,}\\]"," ");
  b=b.replaceAll("(?i)\\s+by\\s+.+?\\s+(i|\\|)?\\s*summary(\\s+study\\s+guide)?.*$","");b=b.replaceAll("(?i)\\s*(\\||i)?\\s*summary\\s+study\\s+guide.*$","");b=b.replaceAll("(?i)\\s+summary\\s*$","");b=b.replaceAll("(?i)\\s*:\\s*from the award-winning.*$","");b=b.replaceAll("(?i)\\s*:\\s*the award-winning.*$","");b=b.replaceAll("(?i)\\s*\\((19|20)\\d\\d\\)\\s*(hardcover|paperback|audiobook|kindle edition|hard.*)?\\s*$","");b=b.replaceAll("(?i)\\s+(hardcover|paperback|audiobook|kindle edition)\\s*$","");b=b.replaceAll("[- ]+\\d{5,}.*$","");b=b.replaceAll("\\s+\\d{6,}\\s*$","");b=b.replaceAll("\\(\\d+\\)\\s*$"," ").replaceAll("\\s+"," ").trim();if(b.matches("(?i)^alive\\b.*andes survivors.*"))return "Alive: The Story of the Andes Survivors";return b;}
 String[] parseAuthorTitle(String name){if(name!=null&&norm(name).contains("jd kirk")&&norm(name).contains("him"))return new String[]{"Him","JD Kirk"};if(name!=null&&name.toLowerCase().contains("andes survivors"))return new String[]{"Alive: The Story of the Andes Survivors","Piers Paul Read"};String b=cleanName(name);
   java.util.regex.Matcher im=java.util.regex.Pattern.compile("(?i)^(.+?)\s*-\s*introduction\s*-\s*(.+)$").matcher(b);
   if(im.find()){String auth=im.group(1).trim();if(auth.contains(","))auth=auth.split(",")[0].trim();return new String[]{im.group(2).trim(),auth};}
   b=b.replaceAll("(?i)^introduction\s*-\s*","").replaceAll("(?i)\s*-\s*introduction$","");
   java.util.regex.Matcher bym=java.util.regex.Pattern.compile("(?i)^(.+?)\\s+by\\s+([^,]+),\\s*(.+)$").matcher(b);if(bym.find())return new String[]{cleanName(bym.group(1)),(bym.group(3).trim()+" "+bym.group(2).trim()).trim()};
   java.util.regex.Matcher pm=java.util.regex.Pattern.compile("^(.+?)['’]s\\s+(.+)$").matcher(b);if(pm.find()&&pm.group(1).trim().split("\\s+").length<=4)return new String[]{pm.group(2).trim(),pm.group(1).trim()};
   java.util.regex.Matcher bm=java.util.regex.Pattern.compile("(?i)^(.+?)\\s+by\\s+(.+)$").matcher(b);if(bm.find()&&bm.group(2).trim().split("\\s+").length<=4)return new String[]{bm.group(1).trim(),bm.group(2).trim()};
   String[] p=b.split(" - ");
  if(p.length>=2){String title=p[1].trim();for(int i=2;i<p.length;i++){if(!p[i].trim().matches("(19|20)\\d\\d"))title+=" - "+p[i].trim();}String auth=p[0].trim();if(auth.contains(",")){String[] ap=auth.split(",",2);if(ap.length==2&&ap[1].trim().split("\\s+").length<=2)auth=ap[1].trim()+" "+ap[0].trim();}return new String[]{cleanName(title),auth};}
  return new String[]{b,""};}
 boolean isImage(String n){n=n.toLowerCase();return n.endsWith(".jpg")||n.endsWith(".jpeg")||n.endsWith(".png")||n.endsWith(".webp");}
 void noteCover(String groupKey,String uri){noteCover(groupKey,uri,"cover");}
 void noteCover(String groupKey,String uri,String name){if(groupKey==null||groupKey.isEmpty()||uri==null||uri.isEmpty())return;
  String ln=name==null?"":name.toLowerCase();boolean named=ln.contains("cover")||ln.contains("folder")||ln.contains("front")||ln.contains("artwork");
  String old=pendingCover.get(groupKey);if(old==null||named)pendingCover.put(groupKey,uri);
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optString("kind").equals("audio")&&(groupKey.equals(j.optString("group"))||groupKey.equals("root:"+j.optString("library")))&&(j.optString("cover").isEmpty()||named||!j.optBoolean("coverIncluded"))){try{j.put("cover",pendingCover.get(groupKey));j.put("coverIncluded",true);}catch(Exception e){}}}save();}
 void removeSplit(String uri,JSONObject keep){JSONArray n=new JSONArray();for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==keep||!uri.equals(j.optString("uri"))||j.optJSONArray("tracks")!=null&&j.optJSONArray("tracks").length()>1)n.put(j);}items=n;}
 void dedupeItems(){try{Map<String,JSONObject> seen=new LinkedHashMap<>();JSONArray out=new JSONArray();boolean changed=false;
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;String key=j.optString("kind")+"|"+j.optString("library","My Library")+"|"+norm(j.optString("title"))+"|"+norm(j.optString("author"));
   JSONObject keep=seen.get(key);if(keep==null){seen.put(key,j);out.put(j);continue;}changed=true;
   // merge richer fields/tracks into first, drop duplicate
   if(keep.optString("cover").isEmpty()&&!j.optString("cover").isEmpty())keep.put("cover",j.optString("cover"));
   if(keep.optString("local").isEmpty()&&!j.optString("local").isEmpty())keep.put("local",j.optString("local"));
   if(j.optBoolean("offline"))keep.put("offline",true);
    if((keep.optJSONArray("chapters")==null||keep.optJSONArray("chapters").length()==0)&&j.optJSONArray("chapters")!=null)keep.put("chapters",j.optJSONArray("chapters"));
    if(keep.optJSONArray("bookmarks")==null&&j.optJSONArray("bookmarks")!=null)keep.put("bookmarks",j.optJSONArray("bookmarks"));
    if(keep.optJSONArray("highlights")==null&&j.optJSONArray("highlights")!=null)keep.put("highlights",j.optJSONArray("highlights"));
   if(j.optInt("conf")>keep.optInt("conf"))keep.put("conf",j.optInt("conf"));
   JSONArray kt=keep.optJSONArray("tracks"),jt=j.optJSONArray("tracks");if(kt==null){kt=new JSONArray();keep.put("tracks",kt);}
   if(jt!=null)for(int k=0;k<jt.length();k++){JSONObject t=jt.optJSONObject(k);boolean dup=false;for(int m=0;m<kt.length();m++)if(t.optString("uri").equals(kt.optJSONObject(m).optString("uri")))dup=true;if(!dup)kt.put(t);}
  }if(changed){items=out;save();}}catch(Exception e){}}
 void addItem(String kind,String file,String uri,String source,String auth){addItem(kind,file,uri,source,auth,null,null);}
 void addItem(String kind,String file,String uri,String source,String auth,String groupName,String groupKey){
  if(kind.equals("audio")&&groupKey!=null){addTrack(file,uri,source,auth,groupName,groupKey);return;}
  for(int i=0;i<items.length();i++){JSONObject x=items.optJSONObject(i);if(uri.equals(x.optString("uri")))return;
   String[] at0=parseAuthorTitle(file);if(kind.equals(x.optString("kind"))&&currentLibrary.equals(x.optString("library"))&&norm(at0[0]).equals(norm(x.optString("title")))&&(at0[1].isEmpty()||x.optString("author").isEmpty()||norm(at0[1]).equals(norm(x.optString("author")))))return;}
  String[] at=parseAuthorTitle(file);
  try{JSONObject j=new JSONObject();j.put("id",UUID.randomUUID().toString());j.put("kind",kind);j.put("title",at[0]);j.put("author",at[1]);j.put("uri",uri);j.put("file",file);j.put("source",source);j.put("auth",auth);j.put("added",System.currentTimeMillis());j.put("library",currentLibrary);
   JSONArray tr=new JSONArray();JSONObject t=new JSONObject();t.put("name",cleanName(file));t.put("uri",uri);t.put("auth",auth);t.put("source",source);tr.put(t);j.put("tracks",tr);
   if(kind.equals("audio")&&pendingCover.containsKey("root:"+currentLibrary)){j.put("cover",pendingCover.get("root:"+currentLibrary));j.put("coverIncluded",true);}if(kind.equals("audio"))applyPendingInfo(j,null);detectSeries(j);items.put(j);save();scanTick();enrich(j);}catch(Exception e){}}
 void addTrack(String file,String uri,String source,String auth,String groupName,String groupKey){
  JSONObject book=null;for(int i=0;i<items.length();i++){JSONObject x=items.optJSONObject(i);if(x!=null&&groupKey.equals(x.optString("group"))&&currentLibrary.equals(x.optString("library"))){book=x;break;}}
  try{if(book==null){String[] at=parseAuthorTitle(groupName);book=new JSONObject();book.put("id",UUID.randomUUID().toString());book.put("kind","audio");book.put("title",at[0]);book.put("author",at[1]);book.put("uri",uri);book.put("file",groupName);book.put("source",source);book.put("auth",auth);book.put("group",groupKey);book.put("added",System.currentTimeMillis());book.put("library",currentLibrary);book.put("tracks",new JSONArray());
    if(pendingCover.containsKey(groupKey)){book.put("cover",pendingCover.get(groupKey));book.put("coverIncluded",true);}applyPendingInfo(book,groupKey);detectSeries(book);items.put(book);scanTick();}
   JSONArray tr=book.optJSONArray("tracks");if(tr==null){tr=new JSONArray();book.put("tracks",tr);}
   for(int i=0;i<tr.length();i++)if(uri.equals(tr.optJSONObject(i).optString("uri"))){save();return;}
   JSONObject t=new JSONObject();t.put("name",cleanName(file));t.put("uri",uri);t.put("auth",auth);t.put("source",source);tr.put(t);
   List<JSONObject> l=new ArrayList<>();for(int i=0;i<tr.length();i++)l.add(tr.getJSONObject(i));
   l.sort((a,b)->natural(a.optString("name"),b.optString("name")));JSONArray sorted=new JSONArray();for(JSONObject x:l)sorted.put(x);book.put("tracks",sorted);
   book.put("uri",sorted.optJSONObject(0).optString("uri"));removeSplit(uri,book);save();
   if(sorted.length()==1)enrich(book);else if(book.optInt("conf")==0)match(book,false);
  }catch(Exception e){}}
 int natural(String a,String b){int i=0,j=0;while(i<a.length()&&j<b.length()){char x=a.charAt(i),y=b.charAt(j);
   if(Character.isDigit(x)&&Character.isDigit(y)){int i2=i,j2=j;while(i2<a.length()&&Character.isDigit(a.charAt(i2)))i2++;while(j2<b.length()&&Character.isDigit(b.charAt(j2)))j2++;
    long na=Long.parseLong(a.substring(i,i2)),nb=Long.parseLong(b.substring(j,j2));if(na!=nb)return Long.compare(na,nb);i=i2;j=j2;}
   else{int c=Character.toLowerCase(x)-Character.toLowerCase(y);if(c!=0)return c;i++;j++;}}return a.length()-b.length();}
 void enrich(JSONObject j){coverEx.execute(()->{try{
   if(j.optString("kind").equals("books")&&j.optString("file").toLowerCase().endsWith(".epub"))epubMeta(j);
   if(j.optString("kind").equals("audio"))id3Meta(j);
  }catch(Exception e){}match(j,false);});}
 void id3Meta(JSONObject j){try{String u=j.optString("uri");if(!(u.startsWith("content:")||u.startsWith("file:")))return;
   MediaMetadataRetriever r=new MediaMetadataRetriever();r.setDataSource(this,Uri.parse(u));
   String album=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),artist=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST);
   if(artist==null)artist=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
   if(album!=null&&!album.trim().isEmpty()&&j.optString("group").isEmpty())j.put("title",cleanName(album));
   if(artist!=null&&!artist.trim().isEmpty()&&j.optString("author").isEmpty())j.put("author",artist.trim());
   byte[] pic=r.getEmbeddedPicture();if(pic!=null&&j.optString("cover").isEmpty()){File f=new File(new File(getCacheDir(),"covers"),j.optString("id")+".img");f.getParentFile().mkdirs();try(OutputStream o=new FileOutputStream(f)){o.write(pic);}j.put("cover","file://"+f.getAbsolutePath());}
   r.release();save();}catch(Exception e){}}
 void epubMeta(JSONObject j){try{Map<String,byte[]> want=new HashMap<>();String opf=null;
   try(InputStream in=openItem(j)){ZipInputStream z=new ZipInputStream(in);ZipEntry e;int guard=0;
    while((e=z.getNextEntry())!=null&&guard++<300){String n=e.getName();String ln=n.toLowerCase();
     if(ln.endsWith(".opf")){opf=new String(readAll(z),StandardCharsets.UTF_8);want.put("__opfdir",n.contains("/")?n.substring(0,n.lastIndexOf('/')+1).getBytes(StandardCharsets.UTF_8):new byte[0]);}
     else if(isImage(ln)&&(ln.contains("cover")||want.size()<4))want.put(n,readAll(z));}}
   if(opf!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?is)<dc:title[^>]*>([^<]+)</dc:title>").matcher(opf);if(m.find())j.put("title",xmlUn(m.group(1).trim()));
    m=java.util.regex.Pattern.compile("(?is)<dc:creator[^>]*>([^<]+)</dc:creator>").matcher(opf);if(m.find())j.put("author",xmlUn(m.group(1).trim()));
    String coverHref=null;m=java.util.regex.Pattern.compile("(?is)<item[^>]+properties=\"[^\"]*cover-image[^\"]*\"[^>]+href=\"([^\"]+)\"").matcher(opf);if(m.find())coverHref=m.group(1);
    if(coverHref==null){m=java.util.regex.Pattern.compile("(?is)<meta[^>]+name=\"cover\"[^>]+content=\"([^\"]+)\"").matcher(opf);
     if(m.find()){java.util.regex.Matcher m2=java.util.regex.Pattern.compile("(?is)<item[^>]+id=\""+java.util.regex.Pattern.quote(m.group(1))+"\"[^>]+href=\"([^\"]+)\"").matcher(opf);if(m2.find())coverHref=m2.group(1);}}
    if(coverHref!=null){String dir=new String(want.getOrDefault("__opfdir",new byte[0]),StandardCharsets.UTF_8);byte[] data=want.get(dir+coverHref);if(data==null)data=want.get(coverHref);
     if(data!=null){File f=new File(new File(getCacheDir(),"covers"),j.optString("id")+".img");f.getParentFile().mkdirs();try(OutputStream o=new FileOutputStream(f)){o.write(data);}j.put("cover","file://"+f.getAbsolutePath());}}}
   if(j.optString("cover").isEmpty())for(Map.Entry<String,byte[]> en:want.entrySet()){if(en.getKey().startsWith("__"))continue;File f=new File(new File(getCacheDir(),"covers"),j.optString("id")+".img");f.getParentFile().mkdirs();try(OutputStream o=new FileOutputStream(f)){o.write(en.getValue());}j.put("cover","file://"+f.getAbsolutePath());break;}
   save();h.post(this::scheduleRender);}catch(Exception e){}}
 String xmlUn(String s){return s.replace("&amp;","&").replace("&lt;","<").replace("&gt;",">").replace("&quot;","\"").replace("&#39;","'");}
 void rescan(){beginScan("Rescanning all libraries");scanEx.execute(()->{for(Map.Entry<String,?> e:sp.getAll().entrySet()){if(e.getKey().startsWith("tree_")&&e.getValue() instanceof String){String[] parts=e.getKey().substring(5).split("\\|",2);currentLibrary=parts.length>1?parts[1]:"My Library";scanTree(Uri.parse((String)e.getValue()),parts[0]);}}h.post(()->endScan(null,"Rescan done"));});}
 EditText field(LinearLayout l,String hint,String val,boolean pass){EditText e=new EditText(this);e.setHint(hint);e.setText(val);if(pass)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);l.addView(e);return e;}
 void webdavForm(){browseGen++;pickerOpen=false;LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),dp(12),dp(16),dp(12));l.setBackgroundColor(BG);
  TextView help=tv("Premiumize WebDAV tutorial:\n1) premiumize.me → Account → check your Customer ID / WebDAV details.\n2) Address is usually https://webdav.premiumize.me\n3) Username = Customer ID, Password = your Premiumize PIN/password shown for WebDAV/FTP.\n4) Folder = ONE folder only, e.g. /My Audiobooks — never leave blank if family books share the account.\nCredentials stay on this phone only.",13,MUT,false);l.addView(help);
  EditText lib=field(l,"Library name e.g. My Audiobooks / Kids' Audiobooks",sp.getString("src_lib",prevTab.equals("books")?"My Books":"My Audiobooks"),false),addr=field(l,"WebDAV address","https://webdav.premiumize.me",false),user=field(l,"Username / Customer ID",sp.getString("dav_user",""),false),pass=field(l,"Password / PIN / API key (masked)","",true),folder=field(l,"Folder — use Browse folders to pick exactly",pmPrefillFolder.isEmpty()?"/":pmPrefillFolder,false);pmPrefillFolder="";
  String[] kinds={"Books","Audiobooks"};Spinner spn=new Spinner(this);spn.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,kinds));spn.setSelection(prevTab.equals("audio")?1:0);l.addView(spn);
  l.addView(btn("📂 Browse folders (connect first)",v->davBrowse(addr.getText().toString(),user.getText().toString(),pass.getText().toString(),folder.getText().toString(),folder)));
  l.addView(btn("📖 Tutorial",v->premiumizeTutorial()));
  ScrollView sv=new ScrollView(this);sv.setBackgroundColor(BG);sv.addView(l);
  AlertDialog wd=new AlertDialog.Builder(this).setTitle("Premiumize WebDAV").setView(sv).setPositiveButton("Connect & scan",(d,w)->{browseGen++;pickerOpen=false;if(premiumizeDlg!=null&&premiumizeDlg.isShowing())premiumizeDlg.dismiss();premiumizeDlg=null;String kind=spn.getSelectedItemPosition()==0?"books":"audio";sp.edit().putString("dav_user",user.getText().toString()).apply();beginScan("Scanning Premiumize",kind);
   currentLibrary=lib.getText().toString().trim().isEmpty()?"My Library":lib.getText().toString().trim();addProfile(currentLibrary);sp.edit().putString("dav_folder",folder.getText().toString().trim()).putString("dav_folder_"+currentLibrary,folder.getText().toString().trim()).putString("dav_kind_"+currentLibrary,kind).putString("dav_addr_"+currentLibrary,addr.getText().toString().trim()).apply();scanEx.execute(()->{try{davWalk(addr.getText().toString().replaceAll("/+$",""),folder.getText().toString().trim(),user.getText().toString().trim(),pass.getText().toString().trim(),kind,0);h.post(()->endScan(kind,"Premiumize scan done ✓"));}catch(Exception e){h.post(()->{scanning=false;if(scanBanner!=null)scanBanner.setVisibility(View.GONE);toast("WebDAV failed: "+e.getMessage());});}});}).setNegativeButton("Cancel",null).create();wd.setOnDismissListener(d->{browseGen++;pickerOpen=false;});wd.show();}

 // Premiumize: REST API first (standard HTTPS, no PROPFIND verb), raw-socket PROPFIND fallback.
 JSONObject pmApi(String path,String apikey)throws Exception{String u="https://www.premiumize.me/api/"+path+(path.contains("?")?"&":"?")+"apikey="+esc(apikey);
  String body=http(u,null);JSONObject j=new JSONObject(body);if(!"success".equals(j.optString("status")))throw new Exception(j.optString("message","Premiumize API error — check API key/PIN"));return j;}
 String pmResolve(String itemId,String apikey)throws Exception{return pmResolve(itemId,apikey,"");}
 String pmResolve(String itemId,String apikey,String name)throws Exception{String cached=streamCache.get(itemId);Long at=streamCacheAt.get(itemId);
  if(cached!=null&&at!=null&&System.currentTimeMillis()-at<3*3600_000L)return cached;
  if(itemId==null||itemId.trim().isEmpty()||itemId.equals("null"))throw new Exception("Premiumize item id missing - rescan this folder");if(apikey==null||apikey.trim().isEmpty())throw new Exception("Premiumize API key missing - re-add source");JSONObject j=pmApi("item/details?id="+esc(itemId.trim()),apikey.trim());
  // link first: stream_link is only populated for transcoded video; mp3/m4b/epub/pdf use link
  String link=j.optString("link");if(link.isEmpty()||link.equals("null"))link=j.optString("stream_link");if(link.isEmpty()||link.equals("null"))link=j.optString("url");if(link.isEmpty()||link.equals("null"))link=j.optString("download_link");
  if(link.startsWith("//"))link="https:"+link;
  if(!link.startsWith("https://")&&!link.startsWith("http://")){
   String fn=name==null?"":name.trim();if(fn.isEmpty())fn=j.optString("name");
   if(!fn.isEmpty())link="https://webdav.premiumize.me/"+Uri.encode(fn);
   else throw new Exception("Premiumize gave no https link - rescan / check key");}
  streamCache.put(itemId,link);streamCacheAt.put(itemId,System.currentTimeMillis());return link;}
 String pmBasicAuth(String auth){if(auth!=null&&auth.startsWith("Basic "))return auth;if(auth!=null&&auth.startsWith("pm:")){String user=sp.getString("dav_user","");if(!user.isEmpty())return "Basic "+Base64.encodeToString((user+":"+auth.substring(3)).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP);}return auth==null?"":auth;}
 void preResolve(JSONObject j){playEx.execute(()->{try{JSONArray tr=j.optJSONArray("tracks");String uri=j.optString("uri"),auth=j.optString("auth");
   if(tr!=null&&tr.length()>0){int t=Math.min(j.optInt("track",0),tr.length()-1);uri=tr.optJSONObject(t).optString("uri");auth=tr.optJSONObject(t).optString("auth");}
   if(uri.startsWith("premiumize://"))pmResolve(uri.substring(13),auth.replace("pm:",""));}catch(Exception e){}});}
 void preResolveLibrary(){playEx.execute(()->{int n=0;for(int i=0;i<items.length()&&n<20;i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optString("kind").equals("audio")){preResolve(j);n++;}}});}
 // Raw TLS HTTP so PROPFIND works despite HttpURLConnection's verb whitelist.
 String propfind(String url,String user,String pass)throws Exception{URL u=new URL(url);int port=u.getPort()>0?u.getPort():443;
  SSLSocket sock=(SSLSocket)SSLSocketFactory.getDefault().createSocket(u.getHost(),port);sock.setSoTimeout(20000);
  String rawPath=u.getPath().isEmpty()?"/":u.getPath();StringBuilder ep=new StringBuilder();for(String seg:rawPath.split("/")){if(seg.isEmpty())continue;ep.append("/").append(Uri.encode(URLDecoder.decode(seg,"UTF-8")));}String path=ep.length()==0?"/":ep.toString();if(u.getQuery()!=null)path+="?"+u.getQuery();
  String req="PROPFIND "+path+" HTTP/1.1\r\nHost: "+u.getHost()+"\r\nDepth: 1\r\nAuthorization: Basic "+Base64.encodeToString((user+":"+pass).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP)+"\r\nContent-Length: 0\r\nConnection: close\r\nUser-Agent: BookSwitch/1.0\r\n\r\n";
  sock.getOutputStream().write(req.getBytes(StandardCharsets.UTF_8));sock.getOutputStream().flush();
  byte[] raw=readAll(sock.getInputStream());sock.close();String resp=new String(raw,StandardCharsets.UTF_8);
  int sp=resp.indexOf(' ');int code=sp>0?Integer.parseInt(resp.substring(sp+1,sp+4)):0;
  if(code>=400)throw new Exception("HTTP "+code+" — check address/user/password/folder");
  int split=resp.indexOf("\r\n\r\n");String body=split>=0?resp.substring(split+4):resp;
  if(resp.toLowerCase().contains("transfer-encoding: chunked"))body=dechunk(body);
  return body;}
 String dechunk(String b){StringBuilder o=new StringBuilder();int i=0;while(i<b.length()){int e=b.indexOf("\r\n",i);if(e<0)break;int n;try{n=Integer.parseInt(b.substring(i,e).trim(),16);}catch(Exception ex){break;}if(n==0)break;o.append(b,e+2,Math.min(b.length(),e+2+n));i=e+2+n+2;}return o.toString();}
 List<String[]> davList(String base,String path,String user,String pass)throws Exception{
  String xml=propfind(base+(path.startsWith("/")?path:"/"+path),user,pass);
  List<String[]> out=new ArrayList<>();java.util.regex.Matcher m=java.util.regex.Pattern.compile("<[^>]*href[^>]*>([^<]+)</[^>]*href>",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(xml);boolean first=true;
  while(m.find()){String href=URLDecoder.decode(m.group(1),"UTF-8");if(first){first=false;continue;}out.add(new String[]{href,href.endsWith("/")?"folder":"file"});}return out;}
 void davWalk(String base,String path,String user,String pass,String kind,int depth)throws Exception{davWalk(base,path,user,pass,kind,depth,null,null);}
 void davWalk(String base,String path,String user,String pass,String kind,int depth,String groupName,String groupKey)throws Exception{
  if(path==null)path="/";path=path.trim();
  if(path.startsWith("pm:")&&depth==0){String id=path.substring(3);pmWalk(id.equals("root")?"":id,pass,kind,depth,null,null);return;}
  if(depth==0){try{String id=pmResolvePath(path,pass);sp.edit().putString("dav_folder","pm:"+(id.isEmpty()?"root":id)).putString("dav_folder_"+currentLibrary,"pm:"+(id.isEmpty()?"root":id)).apply();pmWalk(id,pass,kind,0,null,null);return;}catch(Exception rest){}}
  path="/"+path.replaceAll("^/+","").replaceAll("/+","/");
  if(depth>5)return;
  List<String[]> davEntries=davList(base,path,user,pass);boolean davHasAudio=false;Set<String> davStems=new HashSet<>();
  for(String[] e:davEntries){String nm=e[0].replaceAll("/$","");nm=URLDecoder.decode(nm.substring(nm.lastIndexOf('/')+1),"UTF-8");if("audio".equals(kindFromName(nm))){davHasAudio=true;davStems.add(cleanName(nm));}}
  for(String[] e:davEntries){String href=e[0];String name=href.replaceAll("/$","");name=URLDecoder.decode(name.substring(name.lastIndexOf('/')+1),"UTF-8");
   String childPath=href.startsWith("http")?new URL(href).getPath():href;
   if(e[1].equals("folder"))davWalk(base,childPath,user,pass,kind,depth+1,depth==0?name:groupName,depth==0?"dav:"+childPath:groupKey);
   else if(isImage(name)){if(groupKey!=null)noteCover(groupKey,href.startsWith("http")?href:base+href,name);else if(kind.equals("audio"))noteCover("root:"+currentLibrary,href.startsWith("http")?href:base+href,name);}
   else if(isAudioInfoNote(name,groupName,davHasAudio,davStems))noteInfo(groupKey,href.startsWith("http")?href:base+href,name,"Basic "+Base64.encodeToString((user+":"+pass).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));
   else if(kind.equals(kindFromName(name))){String full=href.startsWith("http")?href:base+href;addItem(kind,name,full,"Premiumize WebDAV","Basic "+Base64.encodeToString((user+":"+pass).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP),groupName,groupKey);}}}
String pmResolvePath(String path,String apikey)throws Exception{String clean=path.replaceAll("^/+|/+$","");if(clean.isEmpty())return "";String id="";
  for(String seg:clean.split("/")){if(seg.trim().isEmpty())continue;JSONObject j=pmApi("folder/list"+(id.isEmpty()?"":"?id="+esc(id)),apikey);JSONArray c=j.optJSONArray("content");String found=null;
   if(c!=null)for(int i=0;i<c.length();i++){JSONObject x=c.getJSONObject(i);if(x.optString("type").equals("folder")&&x.optString("name").equalsIgnoreCase(URLDecoder.decode(seg.trim(),"UTF-8")))found=x.optString("id");}
   if(found==null)throw new Exception("Premiumize folder not found: "+seg+" - use Browse folders");id=found;}return id;}
 void pmWalk(String folderId,String apikey,String kind,int depth,String groupName,String groupKey)throws Exception{if(depth>6)return;
  JSONObject j=pmApi("folder/list"+(folderId.isEmpty()?"":"?id="+esc(folderId)),apikey);JSONArray c=j.optJSONArray("content");if(c==null)return;
  boolean pmHasAudio=false;Set<String> pmStems=new HashSet<>();
  for(int i=0;i<c.length();i++){JSONObject x=c.getJSONObject(i);if("audio".equals(kindFromName(x.optString("name")))){pmHasAudio=true;pmStems.add(cleanName(x.optString("name")));}}
  for(int i=0;i<c.length();i++){JSONObject x=c.getJSONObject(i);String type=x.optString("type"),name=x.optString("name");
   if(type.equals("folder"))pmWalk(x.optString("id"),apikey,kind,depth+1,depth==0?name:groupName,depth==0?"pm:"+x.optString("id"):groupKey);
   else if(isImage(name)){try{if(groupKey!=null)noteCover(groupKey,pmResolve(x.optString("id"),apikey),name);else if(kind.equals("audio"))noteCover("root:"+currentLibrary,pmResolve(x.optString("id"),apikey),name);}catch(Exception e){}}
   else if(isAudioInfoNote(name,groupName,pmHasAudio,pmStems))noteInfo(groupKey,"premiumize://"+x.optString("id"),name,"pm:"+apikey);
   else if(kind.equals(kindFromName(name)))addItem(kind,name,"premiumize://"+x.optString("id"),"Premiumize","pm:"+apikey,groupName,groupKey);}}
 void davBrowse(String base,String user,String pass,String path,EditText folderField){
  if(pickerOpen||(premiumizeDlg!=null&&premiumizeDlg.isShowing()))return;
  pickerOpen=true;int gen=++browseGen;
  LinearLayout load=new LinearLayout(this);load.setOrientation(LinearLayout.VERTICAL);load.setPadding(dp(20),dp(16),dp(20),dp(16));load.setBackgroundColor(0xFF18181B);
  load.addView(tv("Connecting to Premiumize…",16,INK,true));load.addView(new ProgressBar(this));
  AlertDialog loading=new AlertDialog.Builder(this).setView(load).setNegativeButton("Cancel",(d,w)->{browseGen++;pickerOpen=false;}).create();
  premiumizeDlg=loading;loading.setOnDismissListener(d->{if(premiumizeDlg==loading)premiumizeDlg=null;});
  loading.show();
  scanEx.execute(()->{try{
   List<String[]> dirs=new ArrayList<>();String fid="";boolean rest=true;
   try{fid=path.startsWith("pm:")?path.substring(3):"";JSONObject j=pmApi("folder/list"+(fid.isEmpty()?"":"?id="+esc(fid)),pass);
    JSONArray c=j.optJSONArray("content");
    if(c!=null)for(int i=0;i<c.length();i++){JSONObject x=c.getJSONObject(i);if(x.optString("type").equals("folder"))dirs.add(new String[]{x.optString("name"),"pm:"+x.optString("id")});}
   }catch(Exception restErr){rest=false;
    String b=base.replaceAll("/$","");String pth=path==null||path.isEmpty()||path.startsWith("pm:")?"/":path;
    for(String[] e:davList(b,pth,user,pass))if(e[1].equals("folder")){String dp2=e[0].startsWith("http")?new URL(e[0]).getPath():e[0];dirs.add(new String[]{dp2,dp2});}
    fid=pth;}
   final String ffid=fid;final boolean frest=rest;
   h.post(()->{if(loading.isShowing())loading.dismiss();
    if(gen!=browseGen||scanning){pickerOpen=false;return;}
    if(premiumizeDlg!=null&&premiumizeDlg.isShowing()){pickerOpen=false;return;}
    List<String> opts=new ArrayList<>();
    opts.add(frest?"✓ Use this folder":"✓ Use this folder: "+ffid);
    for(String[] d:dirs)opts.add("📁 "+d[0]);
    AlertDialog pd=new AlertDialog.Builder(this).setTitle("Premiumize folder").setItems(opts.toArray(new String[0]),(d,w)->{
      pickerOpen=false;premiumizeDlg=null;
      if(w==0){folderField.setText(frest?(path.startsWith("pm:")?path:"pm:"+(ffid.isEmpty()?"root":ffid)):ffid);
       sp.edit().putString("dav_folder",folderField.getText().toString()).apply();
       if(!scanning)toast("Folder set — tap Connect & scan");}
      else{d.dismiss();h.postDelayed(()->davBrowse(base,user,pass,dirs.get(w-1)[1],folderField),60);}
     }).setNegativeButton("Cancel",(d,w)->{browseGen++;pickerOpen=false;}).create();
    premiumizeDlg=pd;
    pd.setOnDismissListener(d->{if(premiumizeDlg==pd)premiumizeDlg=null;if(gen==browseGen&&premiumizeDlg==null)pickerOpen=false;});
    pd.show();});
  }catch(Exception e){h.post(()->{if(loading.isShowing())loading.dismiss();pickerOpen=false;
    if(gen!=browseGen||scanning)return;String m=e.getMessage()==null?"":e.getMessage();
    toast(m.contains("401")?"Premiumize login rejected — check Customer ID / PIN, then Browse again":"Premiumize browse failed: "+m);});}});}
 void driveForm(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),0,dp(16),0);
  l.addView(tv("Easiest: use “Local / Google Drive folder” — Drive appears in Android's picker, sign-in handled by Google, pick one folder.\n\nAdvanced/API: paste a Google Drive folder ID (from drive.google.com folder URL) + your own Google API key. Folder must be shared “anyone with link” for API-key access. One folder only, so libraries stay separate.",13,MUT,false));
  EditText lib=field(l,"Library name e.g. My Books","My Books",false),fid=field(l,"Drive folder ID","",false),key=field(l,"Google API key","",true);
  String[] kinds={"Books","Audiobooks"};Spinner spn=new Spinner(this);spn.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,kinds));l.addView(spn);
  new AlertDialog.Builder(this).setTitle("Google Drive").setView(l).setPositiveButton("Scan",(d,w)->{String kind=spn.getSelectedItemPosition()==0?"books":"audio";currentLibrary=lib.getText().toString().trim().isEmpty()?"My Library":lib.getText().toString().trim();addProfile(currentLibrary);sp.edit().putString("drive_folder_"+currentLibrary,fid.getText().toString().trim()).putString("drive_kind_"+currentLibrary,kind).putString("drive_key",key.getText().toString().trim()).apply();beginScan("Scanning Drive",kind);scanEx.execute(()->{try{driveWalk(fid.getText().toString().trim(),key.getText().toString().trim(),kind,0);h.post(()->endScan(kind,"Drive scan done ✓"));}catch(Exception e){h.post(()->{scanning=false;if(scanBanner!=null)scanBanner.setVisibility(View.GONE);toast("Drive failed: "+e.getMessage());});}});}).setNegativeButton("Cancel",null).show();}

 void driveSetup(){new AlertDialog.Builder(this).setTitle("Google Drive setup").setMessage("BookSwitch browses Drive inside the app — no greyed-out Android picker.\n\nOne-time setup:\n1) In Google Drive, share the ONE folder you want (e.g. My Books) as “anyone with the link”.\n2) Create a free Google API key: console.cloud.google.com → enable Drive API → Credentials → API key.\n3) Paste the key on the next screen (masked, stays on this phone), then browse and tap “Use this folder”.\n\nTrue Google Sign-In/OAuth needs a registered BookSwitch Google client ID, which does not exist yet — this API-key browser is the honest route for now.").setPositiveButton("Enter API key", (d,w)->driveBrowserForm()).setNegativeButton("Cancel",null).show();}
 void driveBrowserForm(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),0,dp(16),0);
  l.addView(tv("Browse Google Drive inside BookSwitch and pick ONE folder — no greyed-out system picker.\n\nHonest limit: true Google Sign-In/OAuth needs a registered Google client ID for BookSwitch, which does not exist yet, so this uses the Drive API-key browser instead. Setup (one-time): share that Drive folder “anyone with the link”, create a free Google API key (console.cloud.google.com → APIs → Drive API → Credentials), paste it here (masked, stays on phone). Folder ID is in the drive.google.com folder URL; leave it blank to list folders the key can see.",13,MUT,false));
  EditText lib=field(l,"Library name e.g. My Books",sp.getString("src_lib","My Books"),false),key=field(l,"Google API key",sp.getString("drive_key",""),true),fid=field(l,"Start folder ID (from Drive URL)","",false);
  String[] kinds={"Books","Audiobooks"};Spinner spn=new Spinner(this);spn.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,kinds));spn.setSelection(prevTab.equals("audio")?1:0);l.addView(spn);
  ScrollView sv=new ScrollView(this);sv.addView(l);
  new AlertDialog.Builder(this).setTitle("Google Drive — in-app browser").setView(sv)
   .setPositiveButton("Browse folders",(d,w)->{sp.edit().putString("drive_key",key.getText().toString().trim()).apply();currentLibrary=lib.getText().toString().trim().isEmpty()?"My Library":lib.getText().toString().trim();addProfile(currentLibrary);
     driveBrowse(fid.getText().toString().trim(),key.getText().toString().trim(),spn.getSelectedItemPosition()==0?"books":"audio","Drive folder");})
   .setNegativeButton("Cancel",null).show();}
 void driveBrowse(String fid,String key,String kind,String label){if(pickerOpen)return;pickerOpen=true;if(key.isEmpty()){pickerOpen=false;driveSetup();return;}if(false){toast("Paste your Google API key first (see setup text)");return;}toast("Loading Drive folders…");
  ex.execute(()->{try{String qq=fid.isEmpty()?"mimeType='application/vnd.google-apps.folder' and trashed=false":"'"+fid+"' in parents and trashed=false";
   String u="https://www.googleapis.com/drive/v3/files?q="+esc(qq)+"&fields=files(id,name,mimeType)&pageSize=200&key="+esc(key);
   JSONObject j=new JSONObject(http(u,null));JSONArray f=j.optJSONArray("files");List<String[]> dirs=new ArrayList<>();int files=0;
   if(f!=null)for(int i=0;i<f.length();i++){JSONObject x=f.getJSONObject(i);if(x.optString("mimeType").contains("folder"))dirs.add(new String[]{x.optString("name"),x.optString("id")});else if(kindFromName(x.optString("name"))!=null)files++;}
   int fc=files;h.post(()->{pickerOpen=false;List<String> opts=new ArrayList<>();if(!fid.isEmpty())opts.add("✓ Use this folder ("+fc+" matching files here + subfolders)");else opts.add("Pick a folder below ↓");for(String[] d:dirs)opts.add("📁 "+d[0]);
    new AlertDialog.Builder(this).setTitle(label).setItems(opts.toArray(new String[0]),(d,w)->{if(w==0&&fid.isEmpty()){toast("Tap a folder below");return;}if(w==0){sp.edit().putString("drive_folder_"+currentLibrary,fid).putString("drive_kind_"+currentLibrary,kind).putString("drive_key",key).apply();beginScan("Scanning Drive",kind);scanEx.execute(()->{try{driveWalk(fid,key,kind,0);h.post(()->endScan(kind,"Drive scan done ✓"));}catch(Exception e){h.post(()->{scanning=false;if(scanBanner!=null)scanBanner.setVisibility(View.GONE);toast("Drive failed: "+e.getMessage());});}});}
     else driveBrowse(dirs.get(w-1)[1],key,kind,dirs.get(w-1)[0]);}).show();});
  }catch(Exception e){pickerOpen=false;h.post(()->toast("Drive browse failed — check sharing/API key: "+e.getMessage()));}});}
 void driveWalk(String fid,String key,String kind,int depth)throws Exception{driveWalk(fid,key,kind,depth,null,null);}
 void driveWalk(String fid,String key,String kind,int depth,String groupName,String groupKey)throws Exception{if(depth>5)return;String u="https://www.googleapis.com/drive/v3/files?q="+esc("'"+fid+"' in parents and trashed=false")+"&fields=files(id,name,mimeType)&pageSize=200&key="+esc(key);
  JSONObject j=new JSONObject(http(u,null));JSONArray f=j.optJSONArray("files");if(f==null)throw new Exception("no files / check sharing");
  boolean drHasAudio=false;Set<String> drStems=new HashSet<>();
  for(int i=0;i<f.length();i++){JSONObject x=f.getJSONObject(i);if("audio".equals(kindFromName(x.optString("name")))){drHasAudio=true;drStems.add(cleanName(x.optString("name")));}}
  for(int i=0;i<f.length();i++){JSONObject x=f.getJSONObject(i);String name=x.optString("name");
   if(x.optString("mimeType").contains("folder"))driveWalk(x.optString("id"),key,kind,depth+1,depth==0?name:groupName,depth==0?"drive:"+x.optString("id"):groupKey);
   else if(isImage(name)){if(groupKey!=null)noteCover(groupKey,"https://www.googleapis.com/drive/v3/files/"+x.optString("id")+"?alt=media&key="+esc(key),name);else if(kind.equals("audio"))noteCover("root:"+currentLibrary,"https://www.googleapis.com/drive/v3/files/"+x.optString("id")+"?alt=media&key="+esc(key),name);}
   else if(isAudioInfoNote(name,groupName,drHasAudio,drStems))noteInfo(groupKey,"https://www.googleapis.com/drive/v3/files/"+x.optString("id")+"?alt=media&key="+esc(key),name,"");
   else if(kind.equals(kindFromName(name)))addItem(kind,name,"https://www.googleapis.com/drive/v3/files/"+x.optString("id")+"?alt=media&key="+esc(key),"Google Drive","",groupName,groupKey);}}
 void premiumizeHelp(){new AlertDialog.Builder(this).setTitle("🧲 Premiumize cloud download").setMessage("Wishlist = not yet owned. When you find a book/audiobook elsewhere:\n\n1) Copy its magnet/torrent link (only for content you have the right to download — public-domain/free, or your own files. Support authors; BookSwitch hosts nothing).\n2) Paste it into Premiumize (button below, or share a magnet link to Premiumize/your torrent app).\n3) Premiumize downloads it to YOUR cloud. Move it into your BookSwitch folder (e.g. /My Audiobooks).\n4) Back here: ↻ Rescan — it appears in your owned library, streamed from cloud or downloaded offline.\n\nCloud = backup: once it's in Premiumize/Drive it survives a lost phone.").setPositiveButton("Open Premiumize",(d,w)->open("https://www.premiumize.me/")).setNeutralButton("Paste magnet…",(d,w)->magnetForm()).setNegativeButton("Close",null).show();}
 void magnetForm(){EditText e=new EditText(this);e.setHint("magnet:?xt=urn:btih:…");
  new AlertDialog.Builder(this).setTitle("Magnet link").setMessage("Only download content you have the right to. This opens it in Premiumize/your torrent software — BookSwitch doesn't download or host it.").setView(e).setPositiveButton("Send to…",(d,w)->{String m=e.getText().toString().trim();if(m.startsWith("magnet:"))open(m);else toast("That doesn't look like a magnet link");}).setNegativeButton("Cancel",null).show();}
 // ---------- Network / metadata ----------
 byte[] readAll(InputStream in)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))>0)o.write(b,0,n);return o.toByteArray();}
 String http(String u,String auth)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();c.setRequestProperty("User-Agent","BookSwitch/1.0 (Android)");c.setRequestProperty("Accept","application/json");if(auth!=null&&!auth.isEmpty())c.setRequestProperty("Authorization",auth);c.setConnectTimeout(5000);c.setReadTimeout(10000);int code=c.getResponseCode();if(code>=400)throw new Exception("HTTP "+code);return new String(readAll(c.getInputStream()),StandardCharsets.UTF_8);}
 int confidence(String a,String b){Set<String> x=new HashSet<>(Arrays.asList(norm(a).split(" "))),y=new HashSet<>(Arrays.asList(norm(b).split(" ")));x.remove("");y.remove("");if(x.isEmpty()||y.isEmpty())return 0;int hit=0;for(String s:x)if(y.contains(s))hit++;return hit*100/Math.max(x.size(),y.size());}
 String metaKeywords(JSONObject j){String k=(cleanName(j.optString("title"))+" "+j.optString("author")+" "+j.optString("series")).trim();if(k.length()<4)k=cleanName(j.optString("file"));return k.replaceAll(" +"," ");}
 void manualMatch(JSONObject j){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(14),dp(10),dp(14),dp(10));l.setBackgroundColor(0xFF18181B);
  EditText q=new EditText(this);q.setHint("Search title / author / keywords…");q.setText(metaKeywords(j));q.setTextColor(INK);q.setHintTextColor(MUT);q.setSingleLine(true);q.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);l.addView(q);
  TextView status=tv("Keywords auto-filled from this book — edit and search again if needed.",12,MUT,false);l.addView(status);
  LinearLayout results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);ScrollView sv=new ScrollView(this);sv.addView(results);l.addView(sv,new LinearLayout.LayoutParams(-1,dp(380)));
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("🔍 Find better metadata match").setView(l).setNegativeButton("Cancel",null).create();
  Runnable[] search=new Runnable[1];search[0]=()->{String query=q.getText().toString().trim();if(query.isEmpty()){toast("Type some keywords first");return;}status.setText("Searching Google Books / Open Library / iTunes…");results.removeAllViews();
   fetchCandidates(j,query,cand->{status.setText(cand.isEmpty()?"No matches for \""+query+"\" — try fewer/different keywords.":cand.size()+" match(es) — tap the right one:");results.removeAllViews();
    for(JSONObject c:cand){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(6),dp(6),dp(6),dp(6));
     ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(72)));iv.setScaleType(ImageView.ScaleType.CENTER_CROP);iv.setBackgroundColor(0xFF0E3A3A);
     if(!c.optString("cover").isEmpty())loadImg(c.optString("cover"),iv);row.addView(iv);
     TextView tx=tv(c.optInt("conf")+"%  "+c.optString("title")+"\n"+c.optString("author")+(c.optInt("year")>0?" ("+c.optInt("year")+")":""),14,INK,false);tx.setPadding(dp(12),0,0,0);row.addView(tx,new LinearLayout.LayoutParams(0,-2,1));
     row.setOnClickListener(v->{try{applyMatch(j,c);tabViewCache.clear();nowViewCache=null;render();toast("✓ Metadata updated");}catch(Exception e){}dlg.dismiss();});results.addView(row);}});};
  Button sb=btn("🔍 Search",v->search[0].run());sb.setTextColor(0xFFFFFFFF);bgStroke(sb,ACC,999,ACC);l.addView(sb,1);
  q.setOnEditorActionListener((v,a,e)->{search[0].run();return true;});dlg.show();search[0].run();}
 void fetchCandidates(JSONObject j,String query,java.util.function.Consumer<List<JSONObject>> cb){metaEx.execute(()->{List<JSONObject> cand=candidatesFor(j,query);h.post(()->cb.accept(cand));});}
 List<JSONObject> candidatesFor(JSONObject j,String query){
   List<JSONObject> cand=new ArrayList<>();Set<String> seen=new HashSet<>();
   String qTitle=query==null?cleanName(j.optString("title")):query;String qAuthor=query==null?j.optString("author"):"";
   String q=query!=null?query:(qAuthor.isEmpty()?"intitle:\""+qTitle+"\"":"intitle:\""+qTitle+"\" inauthor:\""+qAuthor+"\"");
   try{JSONObject gb=new JSONObject(http("https://www.googleapis.com/books/v1/volumes?maxResults=10&printType=books&q="+esc(q),null));JSONArray it=gb.optJSONArray("items");
    if(it!=null)for(int i=0;i<it.length();i++){JSONObject v=it.getJSONObject(i).optJSONObject("volumeInfo");if(v==null)continue;JSONObject c=new JSONObject();c.put("title",v.optString("title"));JSONArray au=v.optJSONArray("authors");c.put("author",au!=null&&au.length()>0?au.optString(0):"");JSONObject im=v.optJSONObject("imageLinks");if(im!=null){String th=im.optString("thumbnail");if(th.isEmpty())th=im.optString("smallThumbnail");c.put("cover",https(th));}String y=v.optString("publishedDate");if(y.length()>=4)c.put("year",Integer.parseInt(y.substring(0,4)));
     c.put("conf",query!=null?confidence(query,c.optString("title")+" "+c.optString("author")):j.optString("author").isEmpty()?confidence(j.optString("title"),c.optString("title")):(confidence(j.optString("title"),c.optString("title"))+confidence(j.optString("author"),c.optString("author")))/2);if(!isStudyGuide(c.optString("title"))&&!isBadAuthor(c.optString("author"))&&(query!=null||j.optString("author").isEmpty()||c.optString("author").isEmpty()||confidence(j.optString("author"),c.optString("author"))>=50)&&seen.add(norm(c.optString("title")+" "+c.optString("author"))))cand.add(c);}}catch(Exception e){}
   try{JSONObject ol=new JSONObject(http("https://openlibrary.org/search.json?limit=10&language=eng&fields=title,author_name,cover_i,first_publish_year&"+(query==null?"title="+esc(qTitle)+(qAuthor.isEmpty()?"":"&author="+esc(qAuthor)):"q="+esc(query)),null));JSONArray docs=ol.optJSONArray("docs");
    if(docs!=null)for(int i=0;i<docs.length();i++){JSONObject d=docs.getJSONObject(i);JSONObject c=new JSONObject();c.put("title",d.optString("title"));JSONArray au=d.optJSONArray("author_name");c.put("author",au!=null&&au.length()>0?au.optString(0):"");c.put("year",d.optInt("first_publish_year"));if(d.has("cover_i"))c.put("cover","https://covers.openlibrary.org/b/id/"+d.optLong("cover_i")+"-L.jpg");
     c.put("conf",query!=null?confidence(query,c.optString("title")+" "+c.optString("author")):j.optString("author").isEmpty()?confidence(j.optString("title"),c.optString("title")):(confidence(j.optString("title"),c.optString("title"))+confidence(j.optString("author"),c.optString("author")))/2);
     if(!isStudyGuide(c.optString("title"))&&!isBadAuthor(c.optString("author"))&&(query!=null||j.optString("author").isEmpty()||c.optString("author").isEmpty()||confidence(j.optString("author"),c.optString("author"))>=50)&&seen.add(norm(c.optString("title")+" "+c.optString("author"))))cand.add(c);}}catch(Exception e){}
   try{for(JSONObject c:itunesCandidates(j,query))if(!isStudyGuide(c.optString("title"))&&!isBadAuthor(c.optString("author"))&&seen.add(norm(c.optString("title")+" "+c.optString("author"))))cand.add(c);}catch(Exception e){}
   cand.sort((a,b)->(b.optInt("conf")+(b.optString("cover").isEmpty()?0:5))-(a.optInt("conf")+(a.optString("cover").isEmpty()?0:5)));
   return cand.size()>12?new ArrayList<>(cand.subList(0,12)):cand;}
 void match(JSONObject j,boolean manual){if(manual){manualMatch(j);return;}metaEx.execute(()->{
   List<JSONObject> cand=candidatesFor(j,null);int thresh=sp.getInt("conf_thresh",70);
   try{if(j.optString("cover").isEmpty()&&!j.optBoolean("coverIncluded")){for(JSONObject c:cand)if(!c.optString("cover").isEmpty()&&c.optInt("conf")>=50){j.put("cover",c.optString("cover"));save();h.post(this::scheduleRender);break;}}
    if(!cand.isEmpty()&&cand.get(0).optInt("conf")>=thresh)applyMatch(j,cand.get(0));
    else if(!cand.isEmpty()){j.put("suggest",cand.get(0).toString());save();}
   }catch(Exception e){}});}
 boolean isStudyGuide(String t){String x=t==null?"":t.toLowerCase();return x.contains("bookrags")||x.contains("sparknotes")||x.contains("cliffsnotes")||x.contains("summary")||x.contains("study guide")||x.contains("cliffsnotes")||x.contains("sparknotes")||x.contains("analysis of")||x.contains("summary of")||x.contains("notes on ")||x.contains("book notes")||x.contains("bookrags")||x.contains("harold bloom")||x.contains("bloom\u0027s")||x.contains("sparknotes")||x.contains("cliffsnotes");}
 void applyMatch(JSONObject j,JSONObject c)throws Exception{if(isStudyGuide(c.optString("title"))||isBadAuthor(c.optString("author")))return;String[] mat=parseAuthorTitle(c.optString("title"));j.put("title",mat[0]);if(c.optString("author").isEmpty()&&!mat[1].isEmpty())c.put("author",mat[1]);String ca=primaryAuthor(c.optString("author"));if(!ca.isEmpty()&&!isBadAuthor(ca)&&(j.optString("author").isEmpty()||confidence(j.optString("author"),ca)>=50||confidence(j.optString("author"),c.optString("author"))>=50))j.put("author",ca);if(!c.optString("cover").isEmpty()&&!j.optBoolean("coverIncluded"))j.put("cover",c.optString("cover"));j.put("conf",c.optInt("conf"));detectSeries(j);save();h.post(this::scheduleRender);autoOnlineChapters(j);}
 List<JSONObject> itunesCandidates(JSONObject j)throws Exception{return itunesCandidates(j,null);}
 List<JSONObject> itunesCandidates(JSONObject j,String query)throws Exception{List<JSONObject> out=new ArrayList<>();
  String media=j.optString("kind").equals("audio")?"audiobook":"ebook";
  String term=query!=null?query:(cleanName(j.optString("title"))+" "+j.optString("author")).trim();
  JSONObject r=new JSONObject(http("https://itunes.apple.com/search?limit=10&media="+media+"&term="+esc(term),null));
  JSONArray a=r.optJSONArray("results");if(a==null)return out;
  for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);JSONObject c=new JSONObject();
   String t=x.optString("collectionName");if(t.isEmpty())t=x.optString("trackName");c.put("title",t);
   c.put("author",x.optString("artistName"));
   String art=x.optString("artworkUrl100");if(art.isEmpty())art=x.optString("artworkUrl60");
   c.put("cover",https(art.replace("100x100","600x600").replace("60x60","600x600")));
   String rd=x.optString("releaseDate");if(rd.length()>=4)try{c.put("year",Integer.parseInt(rd.substring(0,4)));}catch(Exception e){}
   c.put("conf",query!=null?confidence(query,t+" "+c.optString("author")):j.optString("author").isEmpty()?confidence(j.optString("title"),t):(confidence(j.optString("title"),t)+confidence(j.optString("author"),c.optString("author")))/2);
   if(!t.isEmpty())out.add(c);}return out;}
 void pickMatch(JSONObject j,List<JSONObject> cand0){List<JSONObject> cand=cand0.size()>10?cand0.subList(0,10):cand0;
  if(cand.isEmpty()){toast("No matches found — try 🖼️ Choose cover image");return;}
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(12),dp(8),dp(12),dp(8));l.setBackgroundColor(0xFF18181B);
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Pick the right match").setNegativeButton("Cancel",null).create();
  for(JSONObject c:cand){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(6),dp(6),dp(6),dp(6));
   ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(72)));iv.setScaleType(ImageView.ScaleType.CENTER_CROP);iv.setBackgroundColor(0xFF0E3A3A);
   if(!c.optString("cover").isEmpty())loadImg(c.optString("cover"),iv);row.addView(iv);
   TextView tx=tv(c.optInt("conf")+"%  "+c.optString("title")+"\n"+c.optString("author")+(c.optInt("year")>0?" ("+c.optInt("year")+")":""),14,INK,false);
   tx.setPadding(dp(12),0,0,0);row.addView(tx,new LinearLayout.LayoutParams(0,-2,1));
   row.setOnClickListener(v->{try{applyMatch(j,c);tabViewCache.clear();nowViewCache=null;render();}catch(Exception e){}dlg.dismiss();});
   l.addView(row);}
  ScrollView sv=new ScrollView(this);sv.setBackgroundColor(0xFF18181B);sv.addView(l);dlg.setView(sv);dlg.show();}
 void chooseCover(JSONObject j){new AlertDialog.Builder(this).setTitle("🖼️ Choose cover image").setItems(new String[]{"🌐 Covers from the internet","🔍 Search manually (type keywords / Google Images)","🖼️ Pick from gallery"},(d,w)->{
   if(w==2){coverPickItem=j;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,12);}
   else coverSearch(j,metaKeywords(j));}).show();}
 void coverSearch(JSONObject j,String query){toast("Finding covers…");
  ex.execute(()->{List<JSONObject> opts=new ArrayList<>();Set<String> seenC=new HashSet<>();
   try{for(JSONObject c:itunesCandidates(j,query))if(!c.optString("cover").isEmpty()&&seenC.add(c.optString("cover")))opts.add(c);}catch(Exception e){}
   try{JSONObject gb=new JSONObject(http("https://www.googleapis.com/books/v1/volumes?maxResults=12&q="+esc(query),null));JSONArray it=gb.optJSONArray("items");
    if(it!=null)for(int i=0;i<it.length();i++){JSONObject v=it.getJSONObject(i).optJSONObject("volumeInfo");if(v==null)continue;JSONObject im=v.optJSONObject("imageLinks");if(im==null)continue;
     String th=im.optString("thumbnail");if(th.isEmpty())th=im.optString("smallThumbnail");th=https(th);if(th.isEmpty()||!seenC.add(th))continue;
     JSONObject c=new JSONObject();c.put("title",v.optString("title"));JSONArray au=v.optJSONArray("authors");c.put("author",au!=null&&au.length()>0?au.optString(0):"");c.put("cover",th);opts.add(c);}}catch(Exception e){}
   try{JSONObject ol=new JSONObject(http("https://openlibrary.org/search.json?limit=12&language=eng&fields=title,author_name,cover_i&q="+esc(query),null));JSONArray docs=ol.optJSONArray("docs");
    if(docs!=null)for(int i=0;i<docs.length();i++){JSONObject dd=docs.getJSONObject(i);if(!dd.has("cover_i"))continue;String th="https://covers.openlibrary.org/b/id/"+dd.optLong("cover_i")+"-L.jpg";if(!seenC.add(th))continue;
     JSONObject c=new JSONObject();c.put("title",dd.optString("title"));JSONArray au=dd.optJSONArray("author_name");c.put("author",au!=null&&au.length()>0?au.optString(0):"");c.put("cover",th);opts.add(c);}}catch(Exception e){}
   // Google Books cover images via volumes search is above; also try candidate covers
   try{for(JSONObject c:candidatesFor(j,query))if(!c.optString("cover").isEmpty()&&seenC.add(c.optString("cover")))opts.add(c);}catch(Exception e){}
   h.post(()->coverGrid(j,opts,query));});}
 void coverGrid(JSONObject j,List<JSONObject> opts){coverGrid(j,opts,metaKeywords(j));}
 void coverGrid(JSONObject j,List<JSONObject> opts0,String query){List<JSONObject> opts=new ArrayList<>(opts0);opts.removeIf(c->isStudyGuide(c.optString("title"))||isBadAuthor(c.optString("author")));
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(12),dp(8),dp(12),dp(8));l.setBackgroundColor(0xFF18181B);
  EditText q=new EditText(this);q.setHint("Search covers — title / author / keywords…");q.setText(query);q.setTextColor(INK);q.setHintTextColor(MUT);l.addView(q);
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("🖼️ Tap a cover").setNegativeButton("Cancel",null).create();
  LinearLayout btnRow=new LinearLayout(this);
  Button sb=btn("🔍 Search covers",v->{dlg.dismiss();coverSearch(j,q.getText().toString().trim());});sb.setTextColor(0xFFFFFFFF);bgStroke(sb,ACC,999,ACC);btnRow.addView(sb,new LinearLayout.LayoutParams(0,-2,1));
  Button gb=btn("🌐 Google Images",v->open("https://www.google.com/search?tbm=isch&q="+esc(q.getText().toString().trim()+" book cover")));btnRow.addView(gb,new LinearLayout.LayoutParams(0,-2,1));
  l.addView(btnRow);
  q.setOnEditorActionListener((v,a,e)->{dlg.dismiss();coverSearch(j,q.getText().toString().trim());return true;});
  if(opts.isEmpty())l.addView(tv("No covers found for that search — edit the keywords above (e.g. add author / “collection”), tap Search covers, or open Google Images and save/pick from gallery.",13,MUT,false));
  LinearLayout grid=new LinearLayout(this);grid.setOrientation(LinearLayout.VERTICAL);
  LinearLayout row=null;for(int i=0;i<Math.min(15,opts.size());i++){if(i%3==0){row=new LinearLayout(this);grid.addView(row);}
   JSONObject c=opts.get(i);LinearLayout cell=new LinearLayout(this);cell.setOrientation(LinearLayout.VERTICAL);cell.setPadding(dp(4),dp(4),dp(4),dp(4));
   ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(90),dp(130)));iv.setScaleType(ImageView.ScaleType.CENTER_CROP);iv.setBackgroundColor(0xFF0E3A3A);loadImg(c.optString("cover"),iv);cell.addView(iv);
   TextView tx=tv(c.optString("title")+(c.optString("author").isEmpty()?"":"\n"+c.optString("author")),11,MUT,false);tx.setMaxLines(3);tx.setEllipsize(TextUtils.TruncateAt.END);cell.addView(tx);
   cell.setOnClickListener(v->{try{j.put("cover",c.optString("cover"));j.put("coverIncluded",false);save();tabViewCache.clear();nowViewCache=null;render();toast("Cover updated 🖼️");}catch(Exception e){}dlg.dismiss();});
   row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}
  ScrollView sv=new ScrollView(this);sv.setBackgroundColor(0xFF18181B);sv.addView(grid);l.addView(sv,new LinearLayout.LayoutParams(-1,dp(420)));
  dlg.setView(l);dlg.show();}
 void loadImg(String u0,ImageView iv){String u=https(u0);iv.setTag(u);Bitmap mem=coverMem.get(u);if(mem!=null){iv.setImageBitmap(mem);return;}
  File cf=new File(new File(getCacheDir(),"covers"),Integer.toHexString(u.hashCode())+".img");
  if(cf.exists()&&cf.length()>0){Bitmap b=BitmapFactory.decodeFile(cf.getAbsolutePath());if(b!=null){coverMem.put(u,b);iv.setImageBitmap(b);return;}}
  iv.setImageDrawable(null);iv.setBackgroundColor(0xFF0E3A3A);
  coverEx.execute(()->{try{byte[] data;if(u.startsWith("content:")||u.startsWith("file:")){try(InputStream in=getContentResolver().openInputStream(Uri.parse(u))){data=readAll(in);}}else{HttpURLConnection cn=(HttpURLConnection)new URL(u).openConnection();cn.setConnectTimeout(12000);cn.setReadTimeout(20000);cn.setRequestProperty("User-Agent","BookSwitch/1.0");try(InputStream in=cn.getInputStream()){data=readAll(in);}}
   Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length);if(b!=null){coverMem.put(u,b);cf.getParentFile().mkdirs();try(OutputStream o=new FileOutputStream(cf)){o.write(data);}h.post(()->{if(u.equals(iv.getTag()))iv.setImageBitmap(b);});}}catch(Exception e){}});}
 // ---------- Download / play ----------
 File localFile(JSONObject j){return new File(getExternalFilesDir(null),j.optString("id")+"_"+j.optString("uri").replaceAll(".*/","").replaceAll("[^A-Za-z0-9._-]","_"));}
 void dlNotify(JSONObject j,String txt,int pct){try{NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);nm.createNotificationChannel(new NotificationChannel("downloads","Downloads",NotificationManager.IMPORTANCE_LOW));Notification.Builder nb=new Notification.Builder(this,"downloads").setSmallIcon(R.drawable.logo).setContentTitle("⬇ "+j.optString("title")).setContentText(txt).setOngoing(pct<100);if(pct>=0)nb.setProgress(100,Math.min(100,pct),false);nm.notify(1000+Math.abs(j.optString("id").hashCode()%10000),nb.build());}catch(Exception e){}}
 void dlUpdate(JSONObject j,String txt,int pct){dlProgress.put(j.optString("id"),txt);dlNotify(j,txt,pct);h.post(this::scheduleRender);}
 long copyProgress(JSONObject j,InputStream in,OutputStream o,String label)throws Exception{if(in==null)throw new Exception("no stream from source — rescan/reconnect folder");byte[] b=new byte[65536];int n;long done=0,last=0;while((n=in.read(b))>0){o.write(b,0,n);done+=n;if(done-last>1048576){last=done;dlUpdate(j,label+" "+(done/1048576)+" MB",-1);}}return done;}
 void download(JSONObject j){if(!j.optString("local").isEmpty()&&j.optJSONArray("tracks")==null){toast("Already offline ✓");return;}toast("Downloading for offline…");dlUpdate(j,"Downloading… 0%",0);
  ex.execute(()->{try{JSONArray tr=j.optJSONArray("tracks");
    if(tr!=null&&tr.length()>1){for(int i=0;i<tr.length();i++){JSONObject t=tr.getJSONObject(i);if(!t.optString("local").isEmpty())continue;
      JSONObject one=new JSONObject(j.toString());one.put("uri",t.optString("uri"));one.put("auth",t.optString("auth"));one.put("local","");
      File f=new File(getExternalFilesDir(null),j.optString("id")+"_ch"+i+"_"+t.optString("name").replaceAll("[^A-Za-z0-9._-]","_"));
      dlUpdate(j,"Downloading chapter "+(i+1)+" of "+tr.length(),(i*100)/tr.length());try(InputStream in=openItem(one);OutputStream o=new FileOutputStream(f)){copyProgress(j,in,o,"Chapter "+(i+1)+"/"+tr.length());}t.put("local",f.getAbsolutePath());save();}}
    else{File f=localFile(j);try(InputStream in=openItem(j);OutputStream o=new FileOutputStream(f)){copyProgress(j,in,o,"Downloading");}j.put("local",f.getAbsolutePath());}
    try{j.put("offline",true);}catch(Exception e){}save();dlProgress.remove(j.optString("id"));dlNotify(j,"Offline ready ✓",100);tabViewCache.clear();h.post(()->{if(!tab.equals("now"))render();toast("Offline ready ✓ (cloud copy stays as backup)");});}catch(Exception e){dlProgress.remove(j.optString("id"));String m=e.getMessage()==null?"source returned no file — try rescan, check Premiumize/Drive login":e.getMessage();dlNotify(j,"Download failed: "+m,100);h.post(()->{render();toast("Download failed: "+m);});}});}
 String resolveUri(JSONObject j)throws Exception{String u=j.optString("uri");
  if(u.startsWith("premiumize://"))return pmResolve(u.substring(13),j.optString("auth").replace("pm:",""),j.optString("file"));return u;}
 InputStream openItem(JSONObject j)throws Exception{if(!j.optString("local").isEmpty()&&new File(j.optString("local")).exists())return new FileInputStream(j.optString("local"));
  String u=j.optString("uri");if(u.startsWith("content:")){InputStream in=getContentResolver().openInputStream(Uri.parse(u));if(in==null)throw new Exception("folder permission lost — re-add source");return in;}
  u=resolveUri(j);HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();c.setRequestProperty("User-Agent","BookSwitch/1.0");
  String ba=pmBasicAuth(j.optString("auth"));if(ba.startsWith("Basic ")&&(u.contains("webdav.premiumize.me")||j.optString("auth").startsWith("Basic ")))c.setRequestProperty("Authorization",ba);
  c.setInstanceFollowRedirects(true);int code=c.getResponseCode();if(code>=400)throw new Exception("HTTP "+code);return c.getInputStream();}
 void play(JSONObject j,double frac){playing=j;prewarmed=false;buffering=true;if(PlaybackService.instance!=null)PlaybackService.instance.error="";miniPlay.setText("◌");miniSub.setText("Buffering stream…");nowTxt.setText("🎧 "+j.optString("title")+" — "+j.optString("author"));
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7);
  playEx.execute(()->{try{JSONArray tr=j.optJSONArray("tracks");List<String> uris=new ArrayList<>(),names=new ArrayList<>(),auths=new ArrayList<>();
    if(tr==null||tr.length()==0){uris.add(resolveForPlay(j,j.optString("uri"),j.optString("auth"),j.optString("local")));names.add(j.optString("title"));auths.add(j.optString("auth"));}
    else{int st=frac>0?Math.min(tr.length()-1,(int)(frac*tr.length())):Math.min(j.optInt("track",0),tr.length()-1);
      for(int i=0;i<tr.length();i++){JSONObject t=tr.getJSONObject(i);String local=t.optString("local");if(local.isEmpty()&&tr.length()==1)local=j.optString("local");
      // Resolve ONLY the starting chapter now (direct CDN link) — others resolve lazily/prewarm, so playback starts in ~1-2s.
      uris.add(i==st?resolveForPlay(j,t.optString("uri"),t.optString("auth"),local):(!local.isEmpty()&&new File(local).exists()&&new File(local).length()>0?"file://"+local:t.optString("uri")));names.add(t.optString("name"));auths.add(t.optString("auth"));}}
    Intent i=new Intent(this,PlaybackService.class);i.setAction("play");
    i.putExtra("id",j.optString("id"));i.putExtra("title",j.optString("title"));i.putExtra("author",j.optString("author"));i.putExtra("cover",j.optString("cover"));
    i.putStringArrayListExtra("uris",new ArrayList<>(uris));i.putStringArrayListExtra("names",new ArrayList<>(names));i.putStringArrayListExtra("auths",new ArrayList<>(auths));
    int startTrack=frac>0?Math.min(uris.size()-1,(int)(frac*uris.size())):Math.min(j.optInt("track",0),uris.size()-1);
    int resumePos=frac>0?0:(int)j.optLong("pos");if(resumePos<2000)resumePos=0;
    i.putExtra("track",startTrack);i.putExtra("pos",resumePos);i.putExtra("fracInTrack",frac>0?(frac*uris.size()-startTrack):0);
    i.putExtra("speed",(float)j.optDouble("speed",sp.getFloat("speed",1f)));
    if(android.os.Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
    final int rp=resumePos;h.post(()->toast(rp>0?"Buffering… resuming at "+fmt(rp):"Buffering stream… ▶"));
    try{JSONArray tr2=j.optJSONArray("tracks");if(tr2!=null&&startTrack+1<tr2.length()){JSONObject nt=tr2.optJSONObject(startTrack+1);
     if(nt!=null&&nt.optString("local").isEmpty()&&nt.optString("uri").startsWith("premiumize://")){String link=pmResolve(nt.optString("uri").substring(13),nt.optString("auth").replace("pm:",""));
      Intent pw=new Intent(this,PlaybackService.class);pw.setAction("prewarm");pw.putExtra("track",startTrack+1);pw.putExtra("uri",link);startService(pw);}}}catch(Exception e){}
   }catch(Exception e){String m=e.getMessage()==null?"could not resolve stream link":e.getMessage();h.post(()->{buffering=false;miniPlay.setText("▶");miniSub.setText("Stream failed — tap to retry / download");toast("Stream failed: "+m+" — check Premiumize key/connection, or ⬇ Download offline");});}});}
 String resolveForPlay(JSONObject j,String uri,String auth,String local)throws Exception{
  if(local!=null&&!local.isEmpty()&&new File(local).exists()&&new File(local).length()>0)return "file://"+local;
  if(uri==null||uri.trim().isEmpty()||uri.equals("null"))uri=j.optString("uri");
  if(auth==null||auth.isEmpty())auth=j.optString("auth");
  if(uri==null||uri.trim().isEmpty()||uri.equals("null"))throw new Exception("no stream address saved for this book - rescan its folder");
  uri=uri.trim();
  if(uri.startsWith("premiumize://"))return pmResolve(uri.substring(13),(auth==null?"":auth).replace("pm:" ,""),j.optString("file"));
  if(uri.startsWith("https://")||uri.startsWith("http://")||uri.startsWith("content:")||uri.startsWith("file:"))return uri;
  File f=new File(uri);if(f.exists()&&f.length()>0)return "file://"+f.getAbsolutePath();
  throw new Exception("saved stream address is not a valid https link - rescan its folder");}
 void prewarmNext(){JSONObject j=playing;if(j==null)return;PlaybackService sv=PlaybackService.instance;if(sv==null)return;int nx=sv.track+1;JSONArray tr=j.optJSONArray("tracks");if(tr==null||nx>=tr.length())return;JSONObject t=tr.optJSONObject(nx);if(t==null||!t.optString("local").isEmpty())return;
  playEx.execute(()->{try{String u=resolveForPlay(j,t.optString("uri"),t.optString("auth"),"");Intent i=new Intent(this,PlaybackService.class);i.setAction("prewarm");i.putExtra("track",nx);i.putExtra("uri",u);startService(i);}catch(Exception e){}});}
 void nowPlaying(){if(playing==null){toast("Play an audiobook first");return;}prevTab=tab.equals("now")?prevTab:tab;tab="now";render();}
 TextView nowTimesView;
 void renderNowTimes(){PlaybackService sv=PlaybackService.instance;if(sv==null||playing==null)return;int d=sv.duration(),p=sv.position();
   if(nowElapsed!=null)nowElapsed.setText(fmt(p));if(nowRemain!=null)nowRemain.setText("-"+fmt(Math.max(0,d-p)));
   if(nowChapter!=null)nowChapter.setText(sv.chapterName());
   if(nowPlayBtn!=null)nowPlayBtn.setText(sv.isPlaying()?"⏸":sv.buffering?"◌":"▶");if(nowBuffer!=null)nowBuffer.setVisibility(sv.buffering&&!sv.isPlaying()?View.VISIBLE:View.GONE);
   if(nowSeek!=null&&!seeking){nowSeek.setMax(Math.max(1,d));nowSeek.setProgress(p);}
   if(nowTimesView!=null)nowTimesView.setText(fmt(p)+"  •  -"+fmt(Math.max(0,d-p)));}
 Button roundBtn(String label,int size,int bg,View.OnClickListener l){Button b=btn(label,l);b.setSingleLine(true);b.setTextSize(size>=64?24:16);GradientDrawableBg(b,bg,size/2);return b;}
 void renderNow(){if(playing==null){content.addView(tv("Nothing playing",20,INK,true));return;}
  String key=playing.optString("id")+"|"+playing.optString("cover")+"|"+playing.optString("title")+"|"+playing.optString("author")+"|"+(playing==null?1:playing.optDouble("speed",sp.getFloat("speed",1f)))+"|"+sp.getInt("skip_back",15)+"|"+sp.getInt("skip_fwd",30)+"|"+getResources().getDisplayMetrics().widthPixels;
  if(nowViewCache!=null&&key.equals(nowBuiltKey)){for(View v:nowViewCache){if(v.getParent()instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);content.addView(v);}renderNowTimes();return;}
  LinearLayout wrap=new LinearLayout(this);wrap.setOrientation(LinearLayout.VERTICAL);wrap.setGravity(Gravity.CENTER_HORIZONTAL);wrap.setPadding(dp(8),dp(8),dp(8),dp(8));
  ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);iv.setBackgroundColor(0xFF18181B);
  iv.setAdjustViewBounds(false);iv.setMinimumHeight(dp(200));bgStroke(iv,CARD,18,LINE);iv.setElevation(dp(10));iv.setClipToOutline(true);LinearLayout.LayoutParams ivlp=new LinearLayout.LayoutParams(dp(200),dp(200));ivlp.weight=0f;ivlp.gravity=Gravity.CENTER_HORIZONTAL;ivlp.bottomMargin=dp(16);wrap.addView(iv,ivlp);
  if(!playing.optString("cover").isEmpty())loadImg(playing.optString("cover"),iv);else placeholderCover(iv,playing);
  TextView tt=tv(playing.optString("title"),25,INK,true);tt.setLetterSpacing(-0.01f);tt.setGravity(Gravity.CENTER);tt.setMaxLines(2);tt.setEllipsize(TextUtils.TruncateAt.END);wrap.addView(tt);
  TextView au=tv(playing.optString("author"),16,MUT,false);au.setGravity(Gravity.CENTER);au.setPadding(0,dp(4),0,dp(2));wrap.addView(au);
  nowChapter=tv("",14,ACC,false);nowChapter.setGravity(Gravity.CENTER);nowChapter.setSingleLine(true);nowChapter.setEllipsize(TextUtils.TruncateAt.END);nowChapter.setPadding(0,dp(2),0,dp(14));wrap.addView(nowChapter);
  nowSeek=new SeekBar(this);nowSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){if(u&&nowElapsed!=null)nowElapsed.setText(fmt(p));}public void onStartTrackingTouch(SeekBar s){seeking=true;}public void onStopTrackingTouch(SeekBar s){seeking=false;svcSeekTo(s.getProgress());}});wrap.addView(nowSeek,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout times=new LinearLayout(this);nowElapsed=tv("0:00:00",13,MUT,false);nowRemain=tv("-0:00:00",13,MUT,false);
  times.addView(nowElapsed,new LinearLayout.LayoutParams(0,-2,1));nowRemain.setGravity(Gravity.END);times.addView(nowRemain,new LinearLayout.LayoutParams(0,-2,1));wrap.addView(times);nowBuffer=tv("◌ Buffering stream…",13,0xFFFFFFFF,true);nowBuffer.setGravity(Gravity.CENTER);nowBuffer.setPadding(dp(14),dp(6),dp(14),dp(6));GradientDrawableBg(nowBuffer,0xFF7A4A00,16);nowBuffer.setVisibility(View.GONE);LinearLayout.LayoutParams nblp=new LinearLayout.LayoutParams(-2,-2);nblp.gravity=Gravity.CENTER_HORIZONTAL;nblp.topMargin=dp(8);wrap.addView(nowBuffer,nblp);
  LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL|Gravity.CENTER_HORIZONTAL);r.setPadding(0,dp(16),0,dp(14));
  Button[] tb={roundBtn("⏮",56,CARD,v->svc("prev")),roundBtn("↺"+sp.getInt("skip_back",15),56,CARD,v->svcSeek(-sp.getInt("skip_back",15)*1000)),null,roundBtn(sp.getInt("skip_fwd",30)+"↻",56,CARD,v->svcSeek(sp.getInt("skip_fwd",30)*1000)),roundBtn("⏭",56,CARD,v->svc("next"))};
  nowPlayBtn=roundBtn("▶",72,ACC,v->svc("toggle"));tb[2]=nowPlayBtn;
  for(Button b:tb){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(b==nowPlayBtn?dp(72):dp(56),b==nowPlayBtn?dp(72):dp(56));lp.setMargins(dp(5),0,dp(5),0);r.addView(b,lp);}
  wrap.addView(r);
  Button switchRead=btn(linked(playing)!=null?"⇄ Switch to Read":"⇄ Pair with E-Book",v->switchSide(playing));switchRead.setTextSize(16);switchRead.setTextColor(0xFFFFFFFF);bgStroke(switchRead,ACC,999,ACC);LinearLayout.LayoutParams swlp=new LinearLayout.LayoutParams(-1,dp(50));swlp.setMargins(dp(4),0,dp(4),dp(10));wrap.addView(switchRead,swlp);
  LinearLayout r2=new LinearLayout(this);r2.setPadding(dp(4),0,dp(16),0);
  nowSpeedBtn=btn("Speed "+playing.optDouble("speed",sp.getFloat("speed",1f))+"×",v->speed());Button[] ub={nowSpeedBtn,btn("Sleep timer",v->sleep()),btn("Chapters",v->queue()),btn("Skip ⇄",v->skipConfig()),btn("⇄ Switch to Read",v->switchSide(playing))};
  for(Button b:ub){b.setSingleLine(true);b.setEllipsize(null);b.setTextSize(13);b.setPadding(dp(16),dp(8),dp(16),dp(8));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(46));lp.setMargins(dp(3),0,dp(3),0);r2.addView(b,lp);}
  HorizontalScrollView r2h=new HorizontalScrollView(this);r2h.setHorizontalScrollBarEnabled(false);r2h.addView(r2);wrap.addView(r2h);
  Button back=btn("‹ Back to library",v->{tab="audio";render();});LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(-1,dp(44));blp.topMargin=dp(12);wrap.addView(back,blp);
  content.addView(wrap);
  nowViewCache=new ArrayList<>();nowViewCache.add(wrap);nowBuiltKey=key;renderNowTimes();}
 void nextQueued(){JSONObject best=null;for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optLong("queued")>0&&(best==null||j.optLong("queued")<best.optLong("queued")))best=j;}
  if(best!=null){try{best.put("queued",0);}catch(Exception e){}play(best,0);}}
 void seekChapter(JSONObject j,long startMs){JSONArray tr=j.optJSONArray("tracks");PlaybackService sv=PlaybackService.instance;
   if(tr==null||tr.length()<=1||sv==null){svcSeekTo((int)startMs);return;}
   long total=j.optLong("dur");int curDur=sv.duration();
   // Chapter times from a scan are within the scanned file; if they exceed this track, map across parts by duration share.
   if(total>0&&curDur>0&&startMs>curDur){double frac=(double)startMs/total;int track=Math.min(tr.length()-1,(int)(frac*tr.length()));double inTrack=frac*tr.length()-track;
    try{j.put("track",track);j.put("pos",0);save();}catch(Exception e){}play(j,frac);toast("📑 Chapter — part "+(track+1));return;}
   svcSeekTo((int)startMs);}
 void queue(){if(playing!=null){JSONArray tr=playing.optJSONArray("tracks");JSONArray ch0=playing.optJSONArray("chapters");
   if(ch0!=null&&ch0.length()>1){String[] cn=new String[ch0.length()];for(int i=0;i<ch0.length();i++){JSONObject c=ch0.optJSONObject(i);cn[i]=fmt(c.optLong("startMs"))+"  "+c.optString("name");}
    new AlertDialog.Builder(this).setTitle("Chapters").setItems(cn,(d,w)->seekChapter(playing,ch0.optJSONObject(w).optLong("startMs"))).show();return;}
   if(tr!=null&&tr.length()>1){String[] cn=new String[tr.length()];for(int i=0;i<tr.length();i++){String nm=tr.optJSONObject(i).optString("name");cn[i]=chapterNumberFromName(nm)>=0?nm:(i+1)+". "+nm;}new AlertDialog.Builder(this).setTitle("Chapters").setItems(cn,(d,w)->{Intent it=new Intent(this,PlaybackService.class);it.setAction("track");it.putExtra("track",w);startService(it);}).show();return;}
   JSONArray ch=playing.optJSONArray("chapters");List<String> opts=new ArrayList<>();if(ch!=null)for(int i=0;i<ch.length();i++){JSONObject c=ch.optJSONObject(i);opts.add(fmt(c.optLong("startMs"))+"  "+c.optString("name"));}
   opts.add("＋ Add chapter here");opts.add("📑 Manage chapters");opts.add("⏭ Queue");
   new AlertDialog.Builder(this).setTitle(ch!=null&&ch.length()>0?"Chapters":"Chapters — single file").setItems(opts.toArray(new String[0]),(d,w)->{if(ch!=null&&w<ch.length())svcSeekTo((int)ch.optJSONObject(w).optLong("startMs"));else if(opts.get(w).contains("Add chapter"))addChapterMarker(playing);else if(opts.get(w).contains("Manage"))manageChapters(playing);else showQueueList();}).show();return;}
  showQueueList();}
 void showQueueList(){List<JSONObject>q=new ArrayList<>();for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null&&j.optLong("queued")>0)q.add(j);}q.sort((a,b)->Long.compare(a.optLong("queued"),b.optLong("queued")));
  String[] n=new String[Math.max(1,q.size())];if(q.isEmpty())n[0]="Queue empty — tap ＋Queue on an audiobook";for(int i=0;i<q.size();i++)n[i]=(i+1)+". "+q.get(i).optString("title");
  new AlertDialog.Builder(this).setTitle("⏭ Queue").setItems(n,(d,w)->{if(!q.isEmpty())play(q.get(w),0);}).show();}
 String chaptersText(){if(playing==null)return"";JSONArray tr=playing.optJSONArray("tracks");if(tr==null||tr.length()<=1){JSONArray ch=playing.optJSONArray("chapters");return ch!=null&&ch.length()>0?ch.length()+" chapters — tap Chapters to jump/add markers.":"Single-file audiobook — tap Chapters to detect/create chapters.";}
  StringBuilder sb=new StringBuilder(tr.length()+" chapters — tap Chapters list in Now Playing / Queue to jump:\n");
  for(int i=0;i<tr.length();i++)sb.append(i+1).append(". ").append(tr.optJSONObject(i).optString("name")).append("\n");return sb.toString();}
 void speed(){String[] o={"0.75×","1×","1.25×","1.5×","1.75×","2×","2.5×"};float[] v={.75f,1,1.25f,1.5f,1.75f,2,2.5f};
  new AlertDialog.Builder(this).setTitle("Speed (remembered for this book)").setItems(o,(d,w)->{sp.edit().putFloat("speed",v[w]).apply();if(playing!=null)try{playing.put("speed",(double)v[w]);save();}catch(Exception e){}applySpeed();}).show();}
 void applySpeed(){float v=playing!=null?(float)playing.optDouble("speed",sp.getFloat("speed",1f)):sp.getFloat("speed",1f);Intent i=new Intent(this,PlaybackService.class);i.setAction("speed");i.putExtra("speed",v);startService(i);if(tab.equals("now")&&nowSpeedBtn!=null)nowSpeedBtn.setText("Speed "+v+"×");}
 void skipConfig(){new AlertDialog.Builder(this).setTitle("Skip back").setItems(new String[]{"10s","15s","30s","60s"},(d,w)->{sp.edit().putInt("skip_back",new int[]{10,15,30,60}[w]).apply();
   new AlertDialog.Builder(this).setTitle("Skip forward").setItems(new String[]{"15s","30s","45s","60s"},(x,y)->{sp.edit().putInt("skip_fwd",new int[]{15,30,45,60}[y]).apply();nowViewCache=null;nowBuiltKey="";toast("Skip ↺"+sp.getInt("skip_back",15)+" / "+sp.getInt("skip_fwd",30)+"↻ — also on lock screen");if(tab.equals("now"))render();}).show();}).show();}
 void svcVolume(float v){Intent i=new Intent(this,PlaybackService.class);i.setAction("volume");i.putExtra("vol",v);startService(i);}
 void startSleepTimer(int mins){
  if(sleepCheck!=null)h.removeCallbacks(sleepCheck);svcVolume(1f);sleepEndChapter=false;
  if(mins==0){sleepEndAt=0;toast("Sleep timer off");return;}
  if(mins<0){sleepEndChapter=true;sleepTrack=PlaybackService.instance==null?-1:PlaybackService.instance.track;toast("Sleep at end of chapter 💤");}
  else{sleepEndAt=System.currentTimeMillis()+mins*60000L;sp.edit().putInt("sleep_custom",mins).apply();toast("Sleep in "+mins+" min 💤");}
  sleepCheck=new Runnable(){public void run(){PlaybackService sv=PlaybackService.instance;if(sv==null)return;
    long remain;
    if(sleepEndChapter){if(sv.track!=sleepTrack){svc("pause");svcVolume(1f);toast("Sleep timer 💤");return;}remain=Math.max(0,sv.duration()-sv.position());}
    else remain=sleepEndAt-System.currentTimeMillis();
    if(remain<=0){svc("pause");svcVolume(1f);toast("Sleep timer 💤");return;}
    if(remain<10000)svcVolume(Math.max(0.05f,remain/10000f));
    h.postDelayed(this,1000);}};
  h.postDelayed(sleepCheck,1000);}
 void customSleep(){
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(18),dp(8),dp(18),dp(8));
  EditText e=new EditText(this);e.setHint("Minutes e.g. 25");e.setInputType(InputType.TYPE_CLASS_NUMBER);
  e.setText(String.valueOf(sp.getInt("sleep_custom",25)));e.setSelectAllOnFocus(true);l.addView(e);
  LinearLayout r=new LinearLayout(this);
  for(int m:new int[]{5,10,20,40,90}){Button b=btn(m+"m",v->e.setText(String.valueOf(m)));r.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
  l.addView(r);
  new AlertDialog.Builder(this).setTitle("Custom sleep timer").setMessage("Fade out and pause after this many minutes (1–1440).").setView(l)
   .setPositiveButton("Start", (d,w)->{int mins;try{mins=Integer.parseInt(e.getText().toString().trim());}catch(Exception ex){toast("Enter minutes e.g. 25");return;}
    if(mins<1||mins>1440){toast("Use 1–1440 minutes");return;}startSleepTimer(mins);})
   .setNegativeButton("Cancel",null).show();}
 void sleep(){String[] o={"Off","5 min","10 min","15 min","30 min","45 min","60 min","90 min","End of chapter","Custom…"};
  int[] v={0,5,10,15,30,45,60,90,-1,-2};
  String title="Sleep timer";
  if(sleepEndChapter)title+=" — on: end of chapter";
  else if(sleepEndAt>System.currentTimeMillis())title+=" — on: "+Math.max(1,(sleepEndAt-System.currentTimeMillis()+59999)/60000)+" min left";
  new AlertDialog.Builder(this).setTitle(title).setItems(o,(d,w)->{if(v[w]==-2)customSleep();else startSleepTimer(v[w]);}).show();}
 // ---------- Reader ----------
 void read(JSONObject j){String fn=(j.optString("file")+" "+j.optString("uri")).toLowerCase();String ext0=bookExt(fn);
  if(ext0.equals("pdf")){readPdf(j);return;}
  if(ext0.equals("doc")){toast("Old .doc isn\u2019t supported — save as DOCX, EPUB or PDF");return;}
  LinearLayout load=new LinearLayout(this);load.setOrientation(LinearLayout.VERTICAL);load.setPadding(dp(20),dp(20),dp(20),dp(20));load.setBackgroundColor(0xFF18181B);
  TextView loadTxt=tv("📖 Opening \u201c"+j.optString("title")+"\u201d…",17,INK,true);load.addView(loadTxt);load.addView(new ProgressBar(this));
  ProgressBar loadBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);loadBar.setMax(100);loadBar.setIndeterminate(true);load.addView(loadBar);
  AlertDialog dlg=new AlertDialog.Builder(this).setView(load).setNegativeButton("Cancel",null).create();dlg.show();
  boolean[] done={false};h.postDelayed(()->{if(!done[0]&&dlg.isShowing()){dlg.dismiss();toast("Opening timed out after 45s — cloud slow or file corrupt; try ⬇ Download offline first");}},45000);
  ex.execute(()->{try{List<String[]> chapters=new ArrayList<>();
    File cacheF=null;
    if(j.optString("local").isEmpty()){
     String ext="."+(ext0.isEmpty()?"txt":ext0);
     cacheF=new File(new File(getCacheDir(),"books"),j.optString("id")+ext);cacheF.getParentFile().mkdirs();
     if(!cacheF.exists()||cacheF.length()==0){
      File part=new File(cacheF.getParentFile(),cacheF.getName()+".part");
      h.post(()->loadTxt.setText("⬇ Downloading book… 0%"));
      long total=-1;InputStream in=null;
      String u=j.optString("uri");
      if(u.startsWith("content:")){try(Cursor c=getContentResolver().query(Uri.parse(u),new String[]{OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))total=c.getLong(0);}catch(Exception e){}
       in=getContentResolver().openInputStream(Uri.parse(u));}
      else{String ru=resolveUri(j);HttpURLConnection cn=(HttpURLConnection)new URL(ru).openConnection();
       cn.setRequestProperty("User-Agent","BookSwitch/1.0");if(j.optString("auth").startsWith("Basic "))cn.setRequestProperty("Authorization",j.optString("auth"));
       cn.setInstanceFollowRedirects(true);int code=cn.getResponseCode();if(code>=400)throw new Exception("HTTP "+code);
       total=cn.getContentLengthLong();in=cn.getInputStream();}
      if(in==null)throw new Exception("no stream from source — reconnect folder");
      long tot=total,doneB=0,lastUi=0;
      try(InputStream src=in;FileOutputStream o=new FileOutputStream(part)){byte[] b=new byte[65536];int n;
       while((n=src.read(b))>0){o.write(b,0,n);doneB+=n;
        if(doneB-lastUi>262144){lastUi=doneB;long db=doneB;h.post(()->{if(tot>0){int pct=(int)Math.min(100,db*100/tot);loadBar.setIndeterminate(false);loadBar.setProgress(pct);loadTxt.setText("⬇ Downloading book… "+pct+"% ("+(db/1048576)+" / "+(tot/1048576)+" MB)");}else loadTxt.setText("⬇ Downloading book… "+(db/1048576)+" MB");});}}
       o.flush();}
      if(part.length()==0)throw new Exception("downloaded file was empty");
      if(cacheF.exists())cacheF.delete();if(!part.renameTo(cacheF))throw new Exception("couldn't finish saving book to cache");
     }}
    h.post(()->{loadBar.setIndeterminate(true);loadTxt.setText("📖 Opening \u201c"+j.optString("title")+"\u201d…");});
    try(InputStream in=cacheF!=null?new FileInputStream(cacheF):openItem(j)){
     if(ext0.equals("epub"))chapters=epubChapters(in);
     else{byte[] data=readAll(in);
      if(ext0.equals("fb2"))chapters=fb2Chapters(data);
      else if(ext0.equals("html")||ext0.equals("htm"))chapters=htmlChapters(j.optString("title"),data);
      else if(ext0.equals("rtf"))chapters=chunkChapters(j.optString("title"),rtfText(data));
      else if(ext0.equals("docx"))chapters=docxChapters(j.optString("title"),data);
      else if(ext0.equals("mobi")||ext0.equals("azw")||ext0.equals("azw3"))chapters=mobiChapters(j.optString("title"),data);
      else chapters=chunkChapters(j.optString("title"),decodeText(data));}}
    chapters.removeIf(ch->htmlParas(ch[1]).isEmpty()&&(ch.length<3||ch[2].isEmpty()));
    if(chapters.isEmpty())throw new Exception("no readable text found — file may be corrupt; try Download offline, then Read again");
    List<String[]> fc=chapters;done[0]=true;h.post(()->{dlg.dismiss();showReader(j,fc,j.optInt("readerChapter",-1)>=0?Math.min(fc.size()-1,j.optInt("readerChapter")):Math.min(fc.size()-1,Math.max(0,(int)(j.optDouble("frac",0)*fc.size()))));});
   }catch(Exception e){done[0]=true;h.post(()->{dlg.dismiss();toast("Open failed: "+e.getMessage());});}});}
 List<String[]> epubChapters(InputStream in)throws Exception{Map<String,String> files=new LinkedHashMap<>(),images=new HashMap<>();String opf=null,opfDir="",coverImg="";
  ZipInputStream z=new ZipInputStream(in);ZipEntry e;int guard=0;
  while((e=z.getNextEntry())!=null&&guard++<900){String n=e.getName(),ln=n.toLowerCase();
   if(ln.endsWith(".opf")){opf=new String(readAll(z),StandardCharsets.UTF_8);opfDir=n.contains("/")?n.substring(0,n.lastIndexOf('/')+1):"";}
   else if(ln.endsWith(".xhtml")||ln.endsWith(".html")||ln.endsWith(".htm"))files.put(n,new String(readAll(z),StandardCharsets.UTF_8));
   else if(isImage(ln)){byte[] data=readAll(z);if(data.length>0&&data.length<12*1048576){File dir=new File(getCacheDir(),"epub_images");dir.mkdirs();File f=new File(dir,Integer.toHexString((n+data.length).hashCode())+".img");if(!f.exists()||f.length()!=data.length)try(OutputStream o=new FileOutputStream(f)){o.write(data);}String path=f.getAbsolutePath();images.put(n,path);images.put(n.substring(n.lastIndexOf('/')+1).toLowerCase(),path);if(ln.contains("cover")&&coverImg.isEmpty())coverImg=path;}}}
  List<String[]> out=new ArrayList<>();
  if(opf!=null){Map<String,String> idHref=new HashMap<>();java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?is)<item\b[^>]*>").matcher(opf);
   while(m.find()){String tag=m.group();java.util.regex.Matcher im=java.util.regex.Pattern.compile("id=\"([^\"]+)\"").matcher(tag),hm=java.util.regex.Pattern.compile("href=\"([^\"]+)\"").matcher(tag);if(im.find()&&hm.find())idHref.put(im.group(1),hm.group(1));}
   m=java.util.regex.Pattern.compile("(?is)<itemref[^>]+idref=\"([^\"]+)\"").matcher(opf);
   while(m.find()){String href=idHref.get(m.group(1));if(href==null)continue;String dh=href;try{dh=URLDecoder.decode(href,"UTF-8");}catch(Exception ex2){}String html=files.get(opfDir+dh);if(html==null)html=files.get(dh);if(html==null)html=files.get(opfDir+href);
    if(html!=null){String ct="Chapter "+(out.size()+1);java.util.regex.Matcher hm2=java.util.regex.Pattern.compile("(?is)<(h1|h2|title)[^>]*>(.*?)</\\1>").matcher(html);if(hm2.find()){List<String> tp=htmlParas(hm2.group(2));if(!tp.isEmpty()&&tp.get(0).length()<90)ct=tp.get(0);}
     String img="";java.util.regex.Matcher imm=java.util.regex.Pattern.compile("(?is)<(?:img|image)[^>]+(?:src|xlink:href|href)=\"([^\"]+)\"").matcher(html);
     if(imm.find()){String src=imm.group(1);try{src=URLDecoder.decode(src,"UTF-8");}catch(Exception ex3){}img=images.getOrDefault(src,images.getOrDefault(opfDir+src,images.getOrDefault(src.substring(src.lastIndexOf('/')+1).toLowerCase(),"")));}
     if(htmlParas(html).isEmpty()&&img.isEmpty())continue;
     if(!img.isEmpty()&&htmlParas(html).size()<=1)ct=out.isEmpty()?"Cover":"Illustration";
     out.add(new String[]{ct,html,img});}}}
  if(out.isEmpty())for(Map.Entry<String,String> en:files.entrySet())if(!htmlParas(en.getValue()).isEmpty())out.add(new String[]{"Chapter "+(out.size()+1),en.getValue(),""});
  if(!coverImg.isEmpty()&&(out.isEmpty()||out.get(0).length<3||out.get(0)[2].isEmpty()))out.add(0,new String[]{"Cover","",coverImg});
  return out;}
 String bookExt(String fn){String f=fn==null?"":fn.toLowerCase();int q=f.indexOf('?');if(q>0)f=f.substring(0,q);
  for(String e:new String[]{".epub",".pdf",".txt",".md",".mobi",".azw3",".azw",".fb2",".html",".htm",".rtf",".docx",".doc"})if(f.contains(e+" ")||f.endsWith(e)||f.contains(e+"/"))return e.substring(1);
  return "";}
 String decodeText(byte[] d){
  if(d.length>=3&&(d[0]&255)==0xEF&&(d[1]&255)==0xBB&&(d[2]&255)==0xBF)return new String(d,3,d.length-3,StandardCharsets.UTF_8);
  if(d.length>=2&&(d[0]&255)==0xFF&&(d[1]&255)==0xFE)return new String(d,StandardCharsets.UTF_16LE);
  if(d.length>=2&&(d[0]&255)==0xFE&&(d[1]&255)==0xFF)return new String(d,StandardCharsets.UTF_16BE);
  String head=new String(d,0,Math.min(d.length,300),StandardCharsets.ISO_8859_1).toLowerCase();
  String cs="UTF-8";
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("encoding\\s*=\\s*[\"']([^\"']+)").matcher(head);
  if(m.find())cs=m.group(1);
  else if(head.contains("charset=windows-1251"))cs="windows-1251";
  else if(head.contains("charset=iso-8859-1"))cs="ISO-8859-1";
  try{return new String(d,cs);}catch(Exception e){return new String(d,StandardCharsets.UTF_8);}}
 List<String[]> chunkChapters(String title,String text){
  List<String[]> out=new ArrayList<>();String t=text==null?"":text.trim();if(t.isEmpty())return out;
  // split on chapter headings when present
  String[] parts=t.split("(?im)(?=^\\s*(chapter|part|book)\\s+([0-9]+|[ivxlcdm]+)\\b[^\\n]{0,80}$)");
  if(parts.length>1){for(String part:parts){String p=part.trim();if(p.length()<20)continue;
    String first=p.split("\\n",2)[0].trim();if(first.length()>70)first="Chapter "+(out.size()+1);
    out.add(new String[]{first,"<p>"+TextUtils.htmlEncode(p).replace("\n\n","</p><p>").replace("\n","<br>")+"</p>"});}
   if(!out.isEmpty())return out;}
  int size=9000;
  for(int i=0;i<t.length();i+=size){int end=Math.min(t.length(),i+size);
   if(end<t.length()){int cut=t.lastIndexOf("\n\n",end);if(cut>i+size/2)end=cut;}
   String p=t.substring(i,end).trim();if(p.isEmpty())continue;
   out.add(new String[]{out.isEmpty()?title:"Chapter "+(out.size()+1),"<p>"+TextUtils.htmlEncode(p).replace("\n\n","</p><p>").replace("\n","<br>")+"</p>"});
   i=end-size;}
  return out;}
 List<String[]> fb2Chapters(byte[] d){
  String x=decodeText(d);List<String[]> out=new ArrayList<>();
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?is)<section\\b[^>]*>(.*?)</section>").matcher(x);
  while(m.find()){String sec=m.group(1);String title="Chapter "+(out.size()+1);
   java.util.regex.Matcher tm=java.util.regex.Pattern.compile("(?is)<title[^>]*>(.*?)</title>").matcher(sec);
   if(tm.find()){List<String> tp=htmlParas(tm.group(1));if(!tp.isEmpty())title=tp.get(0);}
   if(htmlParas(sec).toString().length()>30)out.add(new String[]{title,sec});}
  if(out.isEmpty())out.add(new String[]{"Book",x});
  return out;}
 List<String[]> htmlChapters(String title,byte[] d){
  String x=decodeText(d);List<String[]> out=new ArrayList<>();
  String[] parts=x.split("(?i)(?=<h[12]\\b)");
  if(parts.length>1)for(String part:parts){if(htmlParas(part).toString().length()<40)continue;
   String t="Chapter "+(out.size()+1);
   java.util.regex.Matcher tm=java.util.regex.Pattern.compile("(?is)<h[12][^>]*>(.*?)</h[12]>").matcher(part);
   if(tm.find()){List<String> tp=htmlParas(tm.group(1));if(!tp.isEmpty())t=tp.get(0);}
   out.add(new String[]{t,part});}
  if(out.isEmpty())out.add(new String[]{title,x});
  return out;}
 String rtfText(byte[] d){
  String r=new String(d,StandardCharsets.ISO_8859_1);StringBuilder out=new StringBuilder();
  int uc=1,skip=0;
  for(int i=0;i<r.length();i++){char c=r.charAt(i);
   if(c=='{'){ // skip destination groups like fonttbl/colortbl/info
    String ahead=r.substring(i,Math.min(r.length(),i+24)).toLowerCase();
    if(ahead.contains("\\fonttbl")||ahead.contains("\\colortbl")||ahead.contains("\\stylesheet")||ahead.contains("\\info")||ahead.contains("\\pict")||ahead.contains("\\*")){
     int depth=0;while(i<r.length()){if(r.charAt(i)=='{')depth++;else if(r.charAt(i)=='}'){depth--;if(depth==0)break;}i++;}continue;}
    continue;}
   if(c=='}')continue;
   if(c=='\\'&&i+1<r.length()){char n=r.charAt(i+1);
    if(n=='\''&&i+3<r.length()){try{out.append((char)Integer.parseInt(r.substring(i+2,i+4),16));}catch(Exception e){}i+=3;continue;}
    if(n=='\\'||n=='{'||n=='}'){out.append(n);i++;continue;}
    int j=i+1;while(j<r.length()&&Character.isLetter(r.charAt(j)))j++;
    String word=r.substring(i+1,j);int k=j;if(k<r.length()&&(r.charAt(k)=='-'||Character.isDigit(r.charAt(k))))k++;
    while(k<r.length()&&Character.isDigit(r.charAt(k)))k++;
    String num=r.substring(j,k).trim();int val=0;try{val=Integer.parseInt(num);}catch(Exception e){}
    if(word.equals("par")||word.equals("line"))out.append("\n\n");
    else if(word.equals("tab"))out.append(" ");
    else if(word.equals("uc"))uc=Math.max(0,val);
    else if(word.equals("u")){out.append((char)(val<0?val+65536:val));skip=uc;}
    i=k-1;if(i+1<r.length()&&r.charAt(i+1)==' ')i++;
    continue;}
   if(skip>0){skip--;continue;}
   if(c!='\r'&&c!='\n')out.append(c);}
  return out.toString().replaceAll("[ \\t]+"," ").replaceAll("\\n{3,}","\n\n").trim();}
 List<String[]> docxChapters(String title,byte[] d)throws Exception{
  String xml=null;ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(d));ZipEntry e;
  while((e=z.getNextEntry())!=null){if(e.getName().equals("word/document.xml")){xml=new String(readAll(z),StandardCharsets.UTF_8);break;}}
  if(xml==null)throw new Exception("not a valid DOCX (no word/document.xml)");
  StringBuilder text=new StringBuilder();
  java.util.regex.Matcher pm=java.util.regex.Pattern.compile("(?is)<w:p\\b[^>]*>(.*?)</w:p>").matcher(xml);
  while(pm.find()){String para=pm.group(1);StringBuilder line=new StringBuilder();
   java.util.regex.Matcher tm=java.util.regex.Pattern.compile("(?is)<w:t[^>]*>(.*?)</w:t>").matcher(para);
   while(tm.find())line.append(tm.group(1));
   String s=line.toString().replace("&amp;","&").replace("&lt;","<").replace("&gt;",">").replace("&quot;","\"").replace("&apos;","'");
   boolean heading=para.contains("Heading1")||para.contains("Heading 1")||para.contains("\"Title\"");
   if(heading&&s.trim().length()>0)text.append("\n\nChapter ").append(s.trim()).append("\n\n");
   else if(s.trim().length()>0)text.append(s).append("\n\n");}
  return chunkChapters(title,text.toString());}
 int u16(byte[] d,int o){return ((d[o]&255)<<8)|(d[o+1]&255);}
 long u32(byte[] d,int o){return ((long)(d[o]&255)<<24)|((d[o+1]&255)<<16)|((d[o+2]&255)<<8)|(d[o+3]&255);}
 byte[] palmdocDecompress(byte[] in){
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  for(int i=0;i<in.length;){
   int c=in[i++]&255;
   if(c==0)out.write(0);
   else if(c>=1&&c<=8){for(int k=0;k<c&&i<in.length;k++)out.write(in[i++]);}
   else if(c<=0x7F)out.write(c);
   else if(c<=0xBF){if(i>=in.length)break;int c2=in[i++]&255;
    int dist=((c<<8)|c2)>>3&0x7FF;int len=(c2&7)+3;
    byte[] cur=out.toByteArray();int start=cur.length-dist;
    if(start<0)break;
    for(int k=0;k<len;k++){cur=out.toByteArray();out.write(cur[start+k]);}}
   else{out.write(' ');out.write(c^0x80);}}
  return out.toByteArray();}
 List<String[]> mobiChapters(String title,byte[] d)throws Exception{
  if(d.length<86)throw new Exception("MOBI/AZW file too small or corrupt");
  int numRec=u16(d,76);if(numRec<2)throw new Exception("MOBI/AZW has no text records");
  long[] offs=new long[numRec+1];
  for(int i=0;i<numRec;i++)offs[i]=u32(d,78+i*8);
  offs[numRec]=d.length;
  int r0=(int)offs[0];int compression=u16(d,r0);long textLen=u32(d,r0+4);int recCount=u16(d,r0+8);int encryption=u16(d,r0+12);
  if(encryption!=0)throw new Exception("this MOBI/AZW is DRM-encrypted — BookSwitch can't open DRM books; use a DRM-free copy or EPUB");
  if(compression==17480)throw new Exception("HUFF/CDIC-compressed MOBI isn't supported yet — convert to EPUB or uncompressed/PalmDOC MOBI");
  String enc="UTF-8";
  if(d.length>r0+32&&new String(d,r0+16,4,StandardCharsets.ISO_8859_1).equals("MOBI")){
   long code=u32(d,r0+16+12);if(code==1252)enc="windows-1252";}
  ByteArrayOutputStream all=new ByteArrayOutputStream();
  int limit=Math.min(recCount,numRec-1);
  for(int i=1;i<=limit;i++){int start=(int)offs[i],end=(int)offs[i+1];
   if(start<0||end<=start||end>d.length)continue;
   byte[] rec=Arrays.copyOfRange(d,start,end);
   // strip MOBI trailing entries (multibyte + extra data) best-effort
   try{int trail=0;int p=rec.length-1;
    while(p>=0&&(rec[p]&0x80)==0&&rec.length-p<5)p--;
    if(p>=0){int v=0;for(int k=p;k<rec.length;k++)v=(v<<7)|(rec[k]&0x7F);
     if(v>0&&v<rec.length/2)trail=v;}
    if(trail>0&&trail<rec.length)rec=Arrays.copyOf(rec,rec.length-trail);}catch(Exception e){}
   byte[] plain=compression==2?palmdocDecompress(rec):rec;
   all.write(plain);
   if(textLen>0&&all.size()>=textLen)break;}
  byte[] bytes=all.toByteArray();
  if(textLen>0&&bytes.length>textLen)bytes=Arrays.copyOf(bytes,(int)textLen);
  String text;try{text=new String(bytes,enc);}catch(Exception e){text=new String(bytes,StandardCharsets.UTF_8);}
  if(text.trim().length()<50)throw new Exception("no readable text extracted from MOBI/AZW — it may be DRM/KF8-packed; try EPUB");
  if(text.toLowerCase().contains("<html")||text.toLowerCase().contains("<p")||text.toLowerCase().contains("<div"))
   return htmlChapters(title,text.getBytes(StandardCharsets.UTF_8));
  return chunkChapters(title,text);}
 List<String> htmlParas(String html){
  String b=html==null?"":html;
  java.util.regex.Matcher bm=java.util.regex.Pattern.compile("(?is)<body[^>]*>(.*)</body>").matcher(b);if(bm.find())b=bm.group(1);
  b=b.replaceAll("(?is)<script.*?</script>"," ").replaceAll("(?is)<style.*?</style>"," ").replaceAll("(?is)<head.*?</head>"," ");
  b=b.replaceAll("(?i)<br\\s*/?>","\n").replaceAll("(?i)</(p|div|h1|h2|h3|h4|li|tr|blockquote|section|article)>","\n\n").replaceAll("(?i)<(p|div|h1|h2|h3|h4|li|blockquote)[^>]*>","\n\n");
  b=b.replaceAll("(?s)<[^>]+>"," ");
  try{b=Html.fromHtml(b,Html.FROM_HTML_MODE_LEGACY).toString();}catch(Exception e){}
  b=b.replace('\u00a0',' ').replaceAll("[ \\t\\x0B\\f]+"," ").replaceAll(" *\n *","\n").replaceAll("\n{3,}","\n\n").trim();
  b=b.replaceAll("(?i)\\bMyfather\\b","My father").replaceAll("([a-z])([A-Z][a-z]{2,})","$1 $2").replaceAll("([.!?,;:])([A-Z])","$1 $2");
  List<String> out=new ArrayList<>();
  for(String para:b.split("\\n\\n")){String t=para.replace("\n"," ").replaceAll(" +"," ").trim();if(t.length()>=2)out.add(t);}
  if(out.isEmpty()&&b.length()>0)out.add(b);
  return out;}
 void showReader(JSONObject j,List<String[]> chapters,int idx){
  int page=j.optInt("readerChapter",-1)==idx?j.optInt("readerPage",0):0;
  if(page==0&&j.optInt("readerChapter",-1)==idx&&j.optDouble("readerWithin",0)>0)page=-1; // derive from within
  showReaderPage(j,chapters,idx,page,true);}
 List<List<String>> paginate(List<String> paras,int fs){
  int wdp=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);
  int hdp=(int)(getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density);
  int margin=sp.getInt("reader_margin",1);int side=margin==0?14:margin==2?42:24;
  int textW=Math.max(260,Math.min(720,wdp-side*2));
  float spacing=sp.getInt("reader_spacing",1)==0?1.35f:sp.getInt("reader_spacing",1)==2?1.85f:1.6f;
  int lines=Math.max(8,(hdp-230)/(int)Math.max(20,fs*spacing*1.32));
  int charsPerLine=Math.max(24,(int)(textW/(fs*0.60)));
  int budget=Math.max(500,(int)(lines*charsPerLine*0.78));
  List<List<String>> pages=new ArrayList<>();List<String> cur=new ArrayList<>();int used=0;
  for(String para:paras){
   String rest=para;
   while(!rest.isEmpty()){
    int room=budget-used;
    if(room<220&&!cur.isEmpty()){pages.add(cur);cur=new ArrayList<>();used=0;room=budget;}
    if(rest.length()<=room){cur.add(rest);used+=rest.length()+charsPerLine*2;rest="";}
    else{int cut=Math.max(180,room);int spc=rest.lastIndexOf(' ',cut);if(spc>cut*0.55)cut=spc;
     cur.add(rest.substring(0,cut).trim());rest=rest.substring(cut).trim();
     pages.add(cur);cur=new ArrayList<>();used=0;}}}
  if(!cur.isEmpty()||pages.isEmpty())pages.add(cur);
  return pages;}
 void readerAa(JSONObject j,List<String[]> chapters,int cidx,int page){
  String[] opts={"☀ Paper","🌙 Sepia","🌑 Twilight Dark","⬛ Pure Black OLED Night","Font size…","Brightness…","Font: Publisher Default","Font: Serif","Font: Clean Sans","Font: OpenDyslexic-style","Spacing: Compact","Spacing: Normal","Spacing: Relaxed","Margins: Narrow","Margins: Medium","Margins: Wide","Align: Left","Align: Justified","Page animation: Slide","Page animation: Curl","Page animation: Off"};
  new AlertDialog.Builder(this).setTitle("Aa — Text & theme").setItems(opts,(d,w)->{
   if(w<=3)sp.edit().putInt("reader_mode",w==2?3:w==3?2:w).apply();
   else if(w==4){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(20),dp(10),dp(20),dp(10));
    TextView lab=tv("Font size "+sp.getInt("reader_fs",18),16,INK,true);l.addView(lab);
    SeekBar sb=new SeekBar(this);sb.setMax(18);sb.setProgress(sp.getInt("reader_fs",18)-13);
    sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int pr,boolean u){sp.edit().putInt("reader_fs",13+pr).apply();lab.setText("Font size "+(13+pr));}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){showReaderPage(j,chapters,cidx,page,true);}});l.addView(sb);
    new AlertDialog.Builder(this).setTitle("Font size").setView(l).setPositiveButton("Done",(x,y)->showReaderPage(j,chapters,cidx,page,true)).show();return;}
   else if(w==5){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(20),dp(10),dp(20),dp(10));
    TextView lab=tv("Reader brightness "+sp.getInt("reader_brightness",100)+"%",16,INK,true);l.addView(lab);
    SeekBar sb=new SeekBar(this);sb.setMax(95);sb.setProgress(sp.getInt("reader_brightness",100)-5);
    sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int pr,boolean u){int v=5+pr;sp.edit().putInt("reader_brightness",v).apply();lab.setText("Reader brightness "+v+"%");applyReaderBrightness();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});l.addView(sb);
    new AlertDialog.Builder(this).setTitle("Brightness").setView(l).setPositiveButton("Done",null).show();return;}
   else if(w<=9)sp.edit().putInt("reader_font",w-6).apply();
   else if(w<=12)sp.edit().putInt("reader_spacing",w-10).apply();
   else if(w<=15)sp.edit().putInt("reader_margin",w-13).apply();
   else if(w<=17)sp.edit().putBoolean("reader_justify",w==17).apply();else sp.edit().putString("reader_anim",w==18?"slide":w==19?"curl":"off").apply();
   showReaderPage(j,chapters,cidx,page,true);}).show();}
 void applyReaderBrightness(){if(readerDlg==null||readerDlg.getWindow()==null)return;
  WindowManager.LayoutParams lp=readerDlg.getWindow().getAttributes();
  lp.screenBrightness=Math.max(0.05f,Math.min(1f,sp.getInt("reader_brightness",100)/100f));
  readerDlg.getWindow().setAttributes(lp);}
 void showReaderPage(JSONObject j,List<String[]> chapters,int idx,int pageReq,boolean chrome){
  if(chapters==null||chapters.isEmpty()){toast("No readable text in this book");return;}
  idx=Math.max(0,Math.min(idx,chapters.size()-1));final int cidx=idx;
  if(readerDlg!=null&&readerDlg.isShowing())readerDlg.dismiss();
  int mode=sp.getInt("reader_mode",0); // 0 Paper 1 Sepia 2 OLED 3 Twilight
  int bgC=mode==1?0xFFF4ECD8:mode==3?0xFF1C1C1E:mode==2?0xFF000000:0xFFFAF8F5;
  int inkC=mode==1?0xFF2B2218:mode==3?0xFFE8E8EA:mode==2?0xFFEAEAEA:0xFF1A1A1A;
  int fs=sp.getInt("reader_fs",18);
  String imgPath=chapters.get(cidx).length>2?chapters.get(cidx)[2]:"";
  List<String> paras=htmlParas(chapters.get(cidx)[1]);
  boolean imagePage=!imgPath.isEmpty()&&paras.size()<=1;
  List<List<String>> pages=imagePage?Arrays.asList(new ArrayList<String>()):paginate(paras,fs);
  int page=pageReq;
  if(page<0)page=(int)Math.round(j.optDouble("readerWithin",0)*Math.max(0,pages.size()-1));
  page=Math.max(0,Math.min(page,pages.size()-1));final int pg=page;
  double within=pages.size()<=1?0:(double)pg/(pages.size()-1);
  double overall=chapters.size()<=1?within:(cidx+(pages.size()<=1?0:(double)pg/pages.size()))/chapters.size();
  try{j.put("frac",Math.min(1,overall));j.put("readerChapter",cidx);j.put("readerChapterCount",chapters.size());
   j.put("readerChapterName",chapters.get(cidx)[0]);j.put("readerPage",pg);j.put("readerWithin",within);save();}catch(Exception e){}
  FrameLayout rootF=new FrameLayout(this);rootF.setBackgroundColor(bgC);rootF.setClipChildren(true);rootF.setClipToPadding(true);
  boolean[] chromeOn={chrome};
  LinearLayout[] chromeViews=new LinearLayout[2];
  Runnable nextPage=()->{readerDir=1;if(pg<pages.size()-1)showReaderPage(j,chapters,cidx,pg+1,chromeOn[0]);
   else if(cidx<chapters.size()-1)showReaderPage(j,chapters,cidx+1,0,chromeOn[0]);};
  Runnable prevPage=()->{readerDir=-1;if(pg>0)showReaderPage(j,chapters,cidx,pg-1,chromeOn[0]);
   else if(cidx>0)showReaderPage(j,chapters,cidx-1,Integer.MAX_VALUE/2,chromeOn[0]);};
  readerNext=nextPage;readerPrev=prevPage;
  float[] down=new float[3];
  View.OnTouchListener touch=(v,e)->{
   if(e.getAction()==MotionEvent.ACTION_DOWN){down[0]=e.getX();down[1]=e.getY();down[2]=System.currentTimeMillis();}
   else if(e.getAction()==MotionEvent.ACTION_UP){float dx=e.getX()-down[0],dy=e.getY()-down[1];long dt=System.currentTimeMillis()-(long)down[2];
    float w=rootF.getWidth()>0?rootF.getWidth():v.getWidth();int[] loc=new int[2];rootF.getLocationOnScreen(loc);float x=e.getRawX()-loc[0];
    if(Math.abs(dx)>70&&Math.abs(dx)>Math.abs(dy)*1.6){if(dx<0)nextPage.run();else prevPage.run();return true;}
    if(dt<320&&Math.abs(dx)<22&&Math.abs(dy)<22){
     if(x<w*0.30){prevPage.run();return true;}
     if(x>w*0.70){nextPage.run();return true;}
     chromeOn[0]=!chromeOn[0];
     if(chromeViews[0]!=null)chromeViews[0].setVisibility(chromeOn[0]?View.VISIBLE:View.INVISIBLE);
     if(chromeViews[1]!=null)chromeViews[1].setVisibility(chromeOn[0]?View.VISIBLE:View.INVISIBLE);
     return true;}}
   return false;};
  // page content
  LinearLayout pageL=new LinearLayout(this);pageL.setOrientation(LinearLayout.VERTICAL);pageL.setBackgroundColor(bgC);pageL.setClipChildren(true);pageL.setClipToPadding(true);
  int wdp=(int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);
  int margin=sp.getInt("reader_margin",1);int side=margin==0?dp(20):margin==2?dp(44):dp(28);
  if(wdp>=900)side=Math.max(side,dp((wdp-720)/2));else if(wdp>=600)side=Math.max(side,dp(48));
  pageL.setPadding(side,dp(66),side,dp(76));pageL.setClipToPadding(true);
  TextView[] focused={null};
  if(imagePage){ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.FIT_CENTER);iv.setAdjustViewBounds(true);
   Bitmap bmp=BitmapFactory.decodeFile(imgPath);if(bmp!=null)iv.setImageBitmap(bmp);else iv.setImageResource(R.drawable.logo);
   iv.setOnTouchListener(touch);pageL.addView(iv,new LinearLayout.LayoutParams(-1,0,1));
   if(!paras.isEmpty()){TextView cap=tv(paras.get(0),fs,inkC,false);cap.setGravity(Gravity.CENTER);pageL.addView(cap);}}
  else{
   if(pg==0){TextView head=tv(chapters.get(cidx)[0],fs+4,inkC,true);head.setPadding(0,0,0,dp(16));pageL.addView(head);}
   for(String para:pages.get(pg)){
    TextView tvp=new TextView(this);tvp.setText(para);tvp.setTextColor(inkC);tvp.setTextSize(fs);
    int rfont=sp.getInt("reader_font",1);
    tvp.setTypeface(rfont==2?Typeface.SANS_SERIF:rfont==3?Typeface.create("sans-serif-medium",Typeface.NORMAL):Typeface.SERIF);
    if(rfont==3)tvp.setLetterSpacing(0.04f);
    float rsp=sp.getInt("reader_spacing",1)==0?1.35f:sp.getInt("reader_spacing",1)==2?1.85f:1.6f;
    tvp.setLineSpacing(0,rsp);tvp.setIncludeFontPadding(true);tvp.setTextIsSelectable(true);tvp.setPadding(0,dp(2),0,dp(13));
    if(sp.getBoolean("reader_justify",false)&&android.os.Build.VERSION.SDK_INT>=26)tvp.setJustificationMode(android.text.Layout.JUSTIFICATION_MODE_INTER_WORD);
    tvp.setOnTouchListener((v,e)->{focused[0]=(TextView)v;return touch.onTouch(v,e);});
    pageL.addView(tvp,new LinearLayout.LayoutParams(-1,-2));}}
  rootF.addView(pageL,new FrameLayout.LayoutParams(-1,-1));
  String anim=sp.getString("reader_anim","slide");if(!anim.equals("off")&&readerDir!=0){float W=getResources().getDisplayMetrics().widthPixels;
   if(anim.equals("curl")){pageL.setPivotX(readerDir>0?0:W);pageL.setRotationY(readerDir>0?-16:16);pageL.setAlpha(0.65f);pageL.animate().rotationY(0).alpha(1).setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}
   else{pageL.setTranslationX(readerDir*Math.min(W*0.18f,dp(64)));pageL.setAlpha(0.55f);pageL.animate().translationX(0).alpha(1).setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}}
  // top chrome
  LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(10),dp(10),dp(10),dp(6));bar.setBackgroundColor(bgC);bar.setElevation(dp(4));
  Button backB=btn("← Back",v->{if(readerDlg!=null)readerDlg.dismiss();});backB.setTextSize(15);backB.setTextColor(0xFFFFFFFF);bgStroke(backB,ACC,999,ACC);bar.addView(backB);
  TextView ttl=tv(j.optString("title"),15,inkC,true);ttl.setSingleLine(true);ttl.setEllipsize(TextUtils.TruncateAt.END);ttl.setPadding(dp(10),0,dp(6),0);
  bar.addView(ttl,new LinearLayout.LayoutParams(0,-2,1));
  Button swL=btn(linked(j)!=null?"⇄ Listen":"⇄ Pair",v->switchSide(j));swL.setTextSize(14);swL.setTextColor(0xFFFFFFFF);bgStroke(swL,ACC,999,ACC);bar.addView(swL);
  bar.addView(btn("Aa",v->readerAa(j,chapters,cidx,pg)));
  bar.addView(btn("☰",v->{String[] n=new String[chapters.size()];for(int i=0;i<n.length;i++)n[i]=chapterNumberFromName(chapters.get(i)[0])>=0?chapters.get(i)[0]:(i+1)+". "+chapters.get(i)[0];
    new AlertDialog.Builder(this).setTitle("Chapters").setItems(n,(d,w)->showReaderPage(j,chapters,w,0,true)).show();}));
  bar.addView(btn("⋯",v->{
   String[] opts={"🔖 Add bookmark here","🔖 Bookmarks","🖍 Highlight selected text","🔍 Search in book","⇄ Switch to Listen"};
   new AlertDialog.Builder(this).setTitle(j.optString("title")).setItems(opts,(d,w)->{
    if(w==0){try{JSONArray bms=j.optJSONArray("bookmarks");if(bms==null)bms=new JSONArray();
      JSONObject b=new JSONObject();b.put("chapter",cidx);b.put("page",pg);b.put("within",within);b.put("label",chapters.get(cidx)[0]+" · page "+(pg+1));bms.put(b);j.put("bookmarks",bms);save();toast("🔖 Bookmarked");}catch(Exception e){}}
    else if(w==1){JSONArray bms=j.optJSONArray("bookmarks");if(bms==null||bms.length()==0){toast("No bookmarks yet");return;}
      String[] n=new String[bms.length()];for(int i=0;i<n.length;i++)n[i]=bms.optJSONObject(i).optString("label");
      new AlertDialog.Builder(this).setTitle("Bookmarks").setItems(n,(x,y)->{JSONObject b=bms.optJSONObject(y);showReaderPage(j,chapters,b.optInt("chapter"),b.optInt("page",0),true);}).show();}
    else if(w==2){TextView f=focused[0];String sel="";
      if(f!=null&&f.getSelectionStart()>=0&&f.getSelectionEnd()>f.getSelectionStart())sel=f.getText().subSequence(f.getSelectionStart(),f.getSelectionEnd()).toString().trim();
      if(sel.isEmpty()){toast("Long-press to select text first, then ⋯ → Highlight");return;}
      try{JSONArray hl=j.optJSONArray("highlights");if(hl==null)hl=new JSONArray();JSONObject hh=new JSONObject();hh.put("chapter",cidx);hh.put("page",pg);hh.put("text",sel);hl.put(hh);j.put("highlights",hl);save();toast("🖍 Highlight saved");}catch(Exception e){}}
    else if(w==3){EditText e=new EditText(this);e.setHint("Keyword in this book…");
      new AlertDialog.Builder(this).setTitle("Search in book").setView(e).setPositiveButton("Find",(x,y)->{String q=e.getText().toString().trim().toLowerCase();if(q.isEmpty())return;
       int count=0,fc=-1;for(int i=0;i<chapters.size();i++){String tx=String.join(" ",htmlParas(chapters.get(i)[1])).toLowerCase();int at=0;while((at=tx.indexOf(q,at))>=0){count++;if(fc<0)fc=i;at+=q.length();}}
       if(count==0)toast("No matches in this book");
       else{toast(count+" match(es) — first in "+chapters.get(fc)[0]);showReaderPage(j,chapters,fc,0,true);}}).setNegativeButton("Cancel",null).show();}
    else switchSide(j);
   }).show();}));
  FrameLayout.LayoutParams barLp=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);rootF.addView(bar,barLp);
  // pinned footer
  LinearLayout footWrap=new LinearLayout(this);footWrap.setOrientation(LinearLayout.VERTICAL);footWrap.setBackgroundColor(bgC);
  ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);pb.setMax(1000);pb.setProgress((int)(overall*1000));footWrap.addView(pb,new LinearLayout.LayoutParams(-1,dp(3)));
  LinearLayout foot=new LinearLayout(this);foot.setGravity(Gravity.CENTER_VERTICAL);foot.setPadding(dp(12),dp(6),dp(12),dp(10));
  TextView chapTv=tv(chapters.get(cidx)[0],12,inkC,false);chapTv.setSingleLine(true);chapTv.setEllipsize(TextUtils.TruncateAt.END);
  foot.addView(chapTv,new LinearLayout.LayoutParams(0,-2,1));
  TextView pageTv=tv("Page "+(pg+1)+" of "+pages.size(),13,inkC,true);pageTv.setGravity(Gravity.CENTER);foot.addView(pageTv,new LinearLayout.LayoutParams(0,-2,1));
  TextView pctTv=tv(Math.round(overall*100)+"%",13,inkC,true);pctTv.setGravity(Gravity.END);foot.addView(pctTv,new LinearLayout.LayoutParams(0,-2,1));
  Button prevB=btn("‹ Prev",v->prevPage.run());prevB.setContentDescription("Previous page");foot.addView(prevB);
  Button nextB=btn("Next ›",v->nextPage.run());nextB.setContentDescription("Next page");nextB.setTextColor(0xFFFFFFFF);bgStroke(nextB,ACC,999,ACC);foot.addView(nextB);
  footWrap.addView(foot);
  FrameLayout.LayoutParams footLp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);rootF.addView(footWrap,footLp);
  bar.setVisibility(chrome?View.VISIBLE:View.INVISIBLE);footWrap.setVisibility(chrome?View.VISIBLE:View.INVISIBLE);
  chromeViews[0]=bar;chromeViews[1]=footWrap;
  rootF.setOnTouchListener(touch);pageL.setOnTouchListener(touch);
  rootF.setFocusable(true);rootF.setFocusableInTouchMode(true);rootF.requestFocus();
  pageL.setOnClickListener(v->{});
  rootF.setOnGenericMotionListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_BUTTON_PRESS){int[] loc=new int[2];rootF.getLocationOnScreen(loc);float x=e.getRawX()-loc[0];float w=rootF.getWidth();if(x<w*0.30)prevPage.run();else if(x>w*0.70)nextPage.run();return true;}return false;});
  AlertDialog d=new AlertDialog.Builder(this).setView(rootF).create();
  d.setCancelable(true);d.setCanceledOnTouchOutside(false);
  d.setOnDismissListener(x->{if(readerDlg==d)readerDlg=null;});
  readerDlg=d;d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-1);applyReaderBrightness();}
 public boolean dispatchKeyEvent(KeyEvent e){if(readerDlg!=null&&readerDlg.isShowing()&&e.getAction()==KeyEvent.ACTION_DOWN){
   int c=e.getKeyCode();
   if(c==KeyEvent.KEYCODE_DPAD_RIGHT||c==KeyEvent.KEYCODE_PAGE_DOWN||c==KeyEvent.KEYCODE_SPACE||c==KeyEvent.KEYCODE_DPAD_DOWN){if(readerNext!=null)readerNext.run();return true;}
   if(c==KeyEvent.KEYCODE_DPAD_LEFT||c==KeyEvent.KEYCODE_PAGE_UP||c==KeyEvent.KEYCODE_DPAD_UP){if(readerPrev!=null)readerPrev.run();return true;}}
  return super.dispatchKeyEvent(e);}
 public void onBackPressed(){if(readerDlg!=null&&readerDlg.isShowing()){readerDlg.dismiss();return;}super.onBackPressed();}
 void readPdf(JSONObject j){ex.execute(()->{try{File f=j.optString("local").isEmpty()?localFile(j):new File(j.optString("local"));
   if(j.optString("local").isEmpty()){try(InputStream in=openItem(j);OutputStream o=new FileOutputStream(f)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)o.write(b,0,n);}j.put("local",f.getAbsolutePath());save();}
   ParcelFileDescriptor fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer r=new PdfRenderer(fd);
   h.post(()->pdfPage(j,r,fd,(int)(j.optDouble("frac",0)*Math.max(1,r.getPageCount()-1))));}catch(Exception e){h.post(()->toast("PDF failed"));}});}
 void pdfPage(JSONObject j,PdfRenderer r,ParcelFileDescriptor fd,int page){
  if(readerDlg!=null&&readerDlg.isShowing())readerDlg.dismiss();
  page=Math.max(0,Math.min(page,r.getPageCount()-1));final int pg=page;
  PdfRenderer.Page p=r.openPage(page);
  int tw=Math.max(900,getResources().getDisplayMetrics().widthPixels);
  Bitmap bmp=Bitmap.createBitmap(tw,Math.max(900,tw*p.getHeight()/Math.max(1,p.getWidth())),Bitmap.Config.ARGB_8888);
  bmp.eraseColor(Color.WHITE);p.render(bmp,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);p.close();
  try{j.put("frac",r.getPageCount()<=1?0:(double)page/(r.getPageCount()-1));j.put("readerChapter",page);save();}catch(Exception e){}
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setBackgroundColor(0xFF111111);
  LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(6),dp(6),dp(6),dp(2));
  Button backB=btn("← Back",v->{if(readerDlg!=null)readerDlg.dismiss();try{r.close();fd.close();}catch(Exception e){}});backB.setTextColor(0xFFFFFFFF);bgStroke(backB,ACC,999,ACC);bar.addView(backB);
  TextView ttl=tv(j.optString("title"),15,0xFFFFFFFF,true);ttl.setSingleLine(true);ttl.setEllipsize(TextUtils.TruncateAt.END);ttl.setPadding(dp(10),0,dp(6),0);
  bar.addView(ttl,new LinearLayout.LayoutParams(0,-2,1));
  bar.addView(btn("⇄ Listen",v->switchSide(j)));l.addView(bar);
  ImageView iv=new ImageView(this);iv.setImageBitmap(bmp);iv.setAdjustViewBounds(true);iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
  ScrollView sv=new ScrollView(this);sv.addView(iv);l.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  readerNext=()->{if(pg<r.getPageCount()-1)pdfPage(j,r,fd,pg+1);};readerPrev=()->{if(pg>0)pdfPage(j,r,fd,pg-1);};
  float[] down=new float[3];
  sv.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_DOWN){down[0]=e.getX();down[1]=e.getY();down[2]=System.currentTimeMillis();}
   else if(e.getAction()==MotionEvent.ACTION_UP){float dx=e.getX()-down[0],dy=e.getY()-down[1];
    if(Math.abs(dx)>70&&Math.abs(dx)>Math.abs(dy)*1.6){if(dx<0)readerNext.run();else readerPrev.run();return true;}
    if(System.currentTimeMillis()-(long)down[2]<350&&Math.abs(dx)<22&&Math.abs(dy)<22){float w=v.getWidth();if(e.getX()<w*0.30){readerPrev.run();return true;}if(e.getX()>w*0.70){readerNext.run();return true;}}}
   return false;});
  LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER_VERTICAL);nav.setPadding(dp(6),dp(2),dp(6),dp(8));
  nav.addView(btn("‹ Prev",v->{if(pg>0)pdfPage(j,r,fd,pg-1);}),new LinearLayout.LayoutParams(0,-2,1));
  TextView prog=tv("Page "+(page+1)+" / "+r.getPageCount(),13,0xFFFFFFFF,true);prog.setGravity(Gravity.CENTER);
  nav.addView(prog,new LinearLayout.LayoutParams(0,-2,1));
  nav.addView(btn("Next ›",v->{if(pg<r.getPageCount()-1)pdfPage(j,r,fd,pg+1);}),new LinearLayout.LayoutParams(0,-2,1));
  l.addView(nav);
  AlertDialog d=new AlertDialog.Builder(this).setView(l).create();
  d.setCancelable(true);d.setCanceledOnTouchOutside(false);
  d.setOnDismissListener(x->{if(readerDlg==d)readerDlg=null;});
  readerDlg=d;d.show();if(d.getWindow()!=null)d.getWindow().setLayout(-1,-1);}
 // ---------- Wishlist / Discover ----------
 void renderWish(){content.addView(section("⭐ Wishlist"));
  content.addView(tv("Not yet owned. Search, save for later, then get it your way — buy it, borrow it, or send a magnet you have the right to use to Premiumize/your torrent app, drop it in your cloud folder, rescan, and it joins your library. Support authors; only download public-domain/free or content you own. BookSwitch hosts nothing.",13,MUT,false));
  EditText q=new EditText(this);q.setHint("Search books / audiobooks to want…");styleInput(q);q.setSingleLine(true);q.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);q.setOnEditorActionListener((v,act,ev)->{wishSearch(q.getText().toString());return true;});q.setOnKeyListener((v,code,ev)->{if(code==KeyEvent.KEYCODE_ENTER&&ev.getAction()==KeyEvent.ACTION_DOWN){wishSearch(q.getText().toString());return true;}return false;});content.addView(q);
  LinearLayout r=new LinearLayout(this);r.addView(btn("🔎 Search",v->wishSearch(q.getText().toString())),new LinearLayout.LayoutParams(0,-2,1));r.addView(btn("✨ For you",v->discover()),new LinearLayout.LayoutParams(0,-2,1));r.addView(btn("🧲 Magnet help",v->premiumizeHelp()),new LinearLayout.LayoutParams(0,-2,1));content.addView(r);
  LinearLayout csc=card();JSONArray cs0=customSearch();
  csc.addView(tv("🔎 Custom search providers",17,INK,true));
  csc.addView(tv(cs0.length()==0?"Add your own search buttons here — they appear on every wishlist card. Paste a URL template with {title} and {author}.":"Your search buttons: "+customNames()+" — tap to add/edit. They appear on every wishlist card.",13,MUT,false));
  csc.addView(btn(cs0.length()==0?"＋ Add a custom search URL":"✏ Add / edit custom search URLs ("+cs0.length()+")",v->customSearchSettings()));
  content.addView(csc);
  if(wishLoading){LinearLayout lc=card();lc.addView(new ProgressBar(this));lc.addView(tv("Searching…",15,INK,true));content.addView(lc);}
  if(!wishStatus.isEmpty())content.addView(tv(wishStatus,14,ACC,true));
  for(JSONObject rr:wishResults)content.addView(resultCard(rr));
  if(wish.length()==0&&wishResults.isEmpty()&&!wishLoading)content.addView(tv("Wishlist empty — search above, or tap ✨ For you for picks from your library habits.",14,MUT,false));
  for(int i=0;i<wish.length();i++){JSONObject j=wish.optJSONObject(i);if(j!=null)content.addView(wishCard(j));}}
 View wishCard(JSONObject j){LinearLayout c=card();LinearLayout top=new LinearLayout(this);ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(58),dp(84)));if(!j.optString("cover").isEmpty())loadImg(j.optString("cover"),iv);top.addView(iv);
  LinearLayout tx=new LinearLayout(this);tx.setOrientation(LinearLayout.VERTICAL);tx.setPadding(dp(12),0,0,0);tx.addView(tv(j.optString("title"),17,INK,true));tx.addView(tv(j.optString("author"),14,MUT,false));tx.addView(tv(j.optString("why","Wishlist"),12,MUT,false));top.addView(tx);c.addView(top);
  LinearLayout r=new LinearLayout(this);String qq=esc(j.optString("title")+" "+j.optString("author"));
  r.addView(btn("Hardcover",v->open("https://hardcover.app/search?q="+qq)),new LinearLayout.LayoutParams(0,-2,1));
  r.addView(btn("Goodreads",v->open("https://www.goodreads.com/search?q="+qq)),new LinearLayout.LayoutParams(0,-2,1));
  r.addView(btn("Free/legal",v->freeLinks(j)),new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
  JSONArray cs=customSearch();LinearLayout rc=new LinearLayout(this);if(cs.length()==0)rc.addView(btn("🔎 ＋ Add custom search URL",v->customSearchSettings()),new LinearLayout.LayoutParams(0,-2,1));
  else for(int i=0;i<cs.length();i++){JSONObject p=cs.optJSONObject(i);if(p!=null){Button cb=btn("🔎 "+p.optString("name"),v->open(customUrl(p.optString("url"),j)));rc.addView(cb,new LinearLayout.LayoutParams(0,-2,1));}}c.addView(rc);
  LinearLayout r2=new LinearLayout(this);r2.addView(btn("🧲 Premiumize",v->premiumizeHelp()));r2.addView(btn("✓ Got it — rescan",v->{tab="books";rescan();render();}));
  r2.addView(btn("Remove",v->{JSONArray n=new JSONArray();for(int i=0;i<wish.length();i++)if(wish.optJSONObject(i)!=j)n.put(wish.optJSONObject(i));wish=n;save();render();}));c.addView(r2);return c;}

 View resultCard(JSONObject j){LinearLayout c=card();LinearLayout top=new LinearLayout(this);ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(58),dp(84)));iv.setScaleType(ImageView.ScaleType.CENTER_CROP);GradientDrawableBg(iv,0xFF0E3A3A,8);if(!j.optString("cover").isEmpty())loadImg(j.optString("cover"),iv);top.addView(iv);
  LinearLayout tx=new LinearLayout(this);tx.setOrientation(LinearLayout.VERTICAL);tx.setPadding(dp(12),0,0,0);tx.addView(tv(j.optString("title"),16,INK,true));tx.addView(tv(j.optString("author"),13,MUT,false));tx.addView(tv(j.optString("why"),12,MUT,false));top.addView(tx,new LinearLayout.LayoutParams(0,-2,1));c.addView(top);
  LinearLayout r=new LinearLayout(this);r.addView(btn("⭐ Wishlist",v->{wish.put(j);save();wishResults.remove(j);discResults.remove(j);render();toast("⭐ Wishlisted");}),new LinearLayout.LayoutParams(0,-2,1));
  String qq=esc(j.optString("title")+" "+j.optString("author"));
  r.addView(btn("Hardcover",v->open("https://hardcover.app/search?q="+qq)),new LinearLayout.LayoutParams(0,-2,1));r.addView(btn("Goodreads",v->open("https://www.goodreads.com/search?q="+qq)),new LinearLayout.LayoutParams(0,-2,1));r.addView(btn("Free/legal",v->freeLinks(j)),new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
  JSONArray cs=customSearch();LinearLayout rc=new LinearLayout(this);
  if(cs.length()==0)rc.addView(btn("🔎 ＋ Add custom search URL",v->customSearchSettings()),new LinearLayout.LayoutParams(0,-2,1));
  else for(int i=0;i<cs.length();i++){JSONObject pr=cs.optJSONObject(i);if(pr!=null)rc.addView(btn("🔎 "+pr.optString("name"),v->open(customUrl(pr.optString("url"),j))),new LinearLayout.LayoutParams(0,-2,1));}c.addView(rc);
  return c;}
 JSONArray customSearch(){try{return new JSONArray(sp.getString("custom_search","[]"));}catch(Exception e){return new JSONArray();}}
 String customNames(){JSONArray a=customSearch();List<String> n=new ArrayList<>();for(int i=0;i<a.length();i++)n.add(a.optJSONObject(i).optString("name"));return String.join(", ",n);}
 void customSearchSettings(){JSONArray a=customSearch();
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),dp(12),dp(16),dp(12));l.setBackgroundColor(0xFF18181B);
  l.addView(tv("🔎 Custom search providers",19,INK,true));
  l.addView(tv("Your own one-tap search buttons on every Wishlist card (and inside Free/legal).\n\n1) Tap ＋ Add below.\n2) Name the button.\n3) Paste a search URL template using {title} and {author} — e.g.\nhttps://example.com/search?q={title}+{author}\n\nOnly add sources you have the right to use — support authors; BookSwitch hosts nothing.",13,MUT,false));
  if(a.length()==0)l.addView(tv("No custom searches yet — add your first below 👇",14,ACC,true));
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Custom search URLs").setNegativeButton("Done",null).create();
  for(int i=0;i<a.length();i++){int idx=i;JSONObject pr=a.optJSONObject(i);
   l.addView(btn("🔎 "+pr.optString("name")+"  ✏ edit",v->{dlg.dismiss();editCustomSearch(idx);}));
   l.addView(tv(pr.optString("url"),11,MUT,false));}
  Button add=btn("＋ Add a custom search URL",v->{dlg.dismiss();editCustomSearch(-1);});GradientDrawableBg(add,ACC,14);add.setTextSize(16);
  LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(-1,dp(52));alp.topMargin=dp(12);l.addView(add,alp);
  ScrollView sv=new ScrollView(this);sv.setBackgroundColor(0xFF18181B);sv.addView(l);dlg.setView(sv);dlg.show();}
 void editCustomSearch(int idx){JSONArray a=customSearch();JSONObject cur=idx>=0?a.optJSONObject(idx):new JSONObject();
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);
  l.addView(tv("Button name, then the search URL template. Use {title} and {author} where the book title/author should go — e.g. https://example.com/search?q={title}+{author}",13,MUT,false));EditText nm=field(l,"Button name e.g. My Search",cur.optString("name"),false),url=field(l,"https://example.com/search?q={title}+{author}",cur.optString("url"),false);
  AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(idx>=0?"Edit provider":"Add provider").setView(l)
   .setPositiveButton("Save",(d,w)->{try{JSONObject o=new JSONObject();o.put("name",nm.getText().toString().trim());o.put("url",url.getText().toString().trim());
     if(o.optString("name").isEmpty()||!o.optString("url").startsWith("http")){toast("Need a name + http(s) URL template");return;}
     if(idx>=0)a.put(idx,o);else a.put(o);sp.edit().putString("custom_search",a.toString()).apply();toast("Saved — buttons appear on wishlist cards");render();}catch(Exception e){}})
   .setNegativeButton("Cancel",null);
  if(idx>=0)b.setNeutralButton("Delete",(d,w)->{JSONArray n=new JSONArray();for(int i=0;i<a.length();i++)if(i!=idx)n.put(a.optJSONObject(i));sp.edit().putString("custom_search",n.toString()).apply();render();});
  b.show();}
 String customUrl(String tpl,JSONObject j){return tpl.replace("{title}",escPath(j.optString("title"))).replace("{author}",escPath(j.optString("author")));}
 void freeLinks(JSONObject j){String qq=esc(j.optString("title")+" "+j.optString("author"));JSONArray cs=customSearch();
  List<String> names=new ArrayList<>(Arrays.asList("Project Gutenberg (free ebooks)","LibriVox (free audiobooks)","Open Library (borrow)","Internet Archive","Web search"));
  List<String> urls=new ArrayList<>(Arrays.asList("https://www.gutenberg.org/ebooks/search/?query="+qq,"https://librivox.org/search?q="+qq,"https://openlibrary.org/search?q="+qq,"https://archive.org/search?query="+qq,"https://duckduckgo.com/?q="+qq+"+book"));
  for(int i=0;i<cs.length();i++){JSONObject p=cs.optJSONObject(i);if(p!=null){names.add("🔎 "+p.optString("name")+" (your custom search)");urls.add(customUrl(p.optString("url"),j));}}
  names.add("＋ Add/edit custom search providers");urls.add("");
  new AlertDialog.Builder(this).setTitle("Get it legally / free + your searches").setItems(names.toArray(new String[0]),(d,w)->{if(urls.get(w).isEmpty())customSearchSettings();else open(urls.get(w));}).show();}
 void wishSearch(String q){if(q.trim().isEmpty()){toast("Type a title or author");return;}int gen=taskGen;tab="wish";wishLoading=true;wishStatus="";wishResults.clear();render();String[] err={""};searchEx.execute(()->{
   List<JSONObject> out=new ArrayList<>();Set<String> seenW=new HashSet<>();
   try{JSONObject gb=new JSONObject(http("https://www.googleapis.com/books/v1/volumes?maxResults=20&printType=books&q="+esc(q.trim()),null));JSONArray it=gb.optJSONArray("items");
    if(it!=null)for(int i=0;i<it.length()&&out.size()<12;i++){JSONObject v=it.getJSONObject(i).optJSONObject("volumeInfo");if(v==null)continue;String key=norm(v.optString("title"));if(key.isEmpty()||!seenW.add(key))continue;
     JSONObject c=new JSONObject();c.put("title",v.optString("title"));JSONArray au=v.optJSONArray("authors");c.put("author",au!=null&&au.length()>0?au.optString(0):"");JSONObject im=v.optJSONObject("imageLinks");if(im!=null)c.put("cover",im.optString("thumbnail").replace("http:","https:"));c.put("why","Google Books result");out.add(c);}}catch(Exception e){err[0]=e.getMessage();}
   try{JSONObject ol=new JSONObject(http("https://openlibrary.org/search.json?limit=25&language=eng&fields=title,author_name,cover_i,language&q="+esc(q.trim()),null));JSONArray docs=ol.optJSONArray("docs");
    if(docs!=null)for(int i=0;i<docs.length()&&out.size()<12;i++){JSONObject d=docs.getJSONObject(i);JSONArray lang=d.optJSONArray("language");boolean eng=lang==null;if(lang!=null)for(int k=0;k<lang.length();k++)if(lang.optString(k).equals("eng"))eng=true;String key=norm(d.optString("title"));if(!eng||key.isEmpty()||!seenW.add(key))continue;
     JSONObject c=new JSONObject();c.put("title",d.optString("title"));JSONArray au=d.optJSONArray("author_name");c.put("author",au!=null&&au.length()>0?au.optString(0):"");if(d.has("cover_i"))c.put("cover","https://covers.openlibrary.org/b/id/"+d.optLong("cover_i")+"-M.jpg");c.put("why","Open Library result");out.add(c);}}catch(Exception e){}
   h.post(()->{wishLoading=false;wishResults=out;wishStatus=out.isEmpty()?"No matches found for “"+q.trim()+"”"+(err[0].isEmpty()?" — try title + author":" ("+err[0]+")"):out.size()+" result(s) for “"+q.trim()+"” — tap ⭐ to wishlist";if(tab.equals("wish"))render();});});}
 void pickWish(List<JSONObject> out){if(out.isEmpty()){toast("No results");return;}String[] n=new String[out.size()];for(int i=0;i<out.size();i++)n[i]=out.get(i).optString("title")+" — "+out.get(i).optString("author");
  new AlertDialog.Builder(this).setTitle("Add to wishlist").setItems(n,(d,w)->{wish.put(out.get(w));save();render();toast("⭐ Wishlisted");}).show();}
 void discover(){int gen=taskGen;if(!tab.equals("wish"))tab="discover";discLoading=true;discStatus="";discResults.clear();render();String[] err={""};searchEx.execute(()->{
   Map<String,Integer> auth=new HashMap<>();Set<String> owned=new HashSet<>();Set<String> seen=new HashSet<>();
   for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;owned.add(norm(j.optString("title")));if(!j.optString("author").isEmpty())auth.merge(j.optString("author"),j.optLong("pos")>0||j.optDouble("frac")>0?3:1,Integer::sum);}
   for(int i=0;i<wish.length();i++){JSONObject j=wish.optJSONObject(i);if(j!=null){owned.add(norm(j.optString("title")));if(!j.optString("author").isEmpty())auth.merge(j.optString("author"),2,Integer::sum);}}
   List<String> top=new ArrayList<>(auth.keySet());top.sort((a,b)->auth.get(b)-auth.get(a));if(top.size()>3)top=top.subList(0,3);
   if(top.isEmpty())top.add("classic literature");
   List<JSONObject> out=new ArrayList<>();
   for(String a:top){
    try{JSONObject gb=new JSONObject(http("https://www.googleapis.com/books/v1/volumes?maxResults=20&printType=books&langRestrict=en&q="+esc("inauthor:\""+a+"\""),null));JSONArray it=gb.optJSONArray("items");
     if(it!=null)for(int i=0;i<it.length()&&out.size()<15;i++){JSONObject v=it.getJSONObject(i).optJSONObject("volumeInfo");if(v==null)continue;String key=norm(v.optString("title"));if(key.isEmpty()||owned.contains(key)||!seen.add(key))continue;
      JSONObject c=new JSONObject();c.put("title",v.optString("title"));JSONArray au=v.optJSONArray("authors");c.put("author",au!=null&&au.length()>0?au.optString(0):a);JSONObject im=v.optJSONObject("imageLinks");if(im!=null)c.put("cover",im.optString("thumbnail").replace("http:","https:"));c.put("why","Because you read/listen to "+a);out.add(c);}}catch(Exception e){}
    try{JSONObject ol=new JSONObject(http("https://openlibrary.org/search.json?limit=25&language=eng&fields=title,author_name,cover_i,language&author="+esc(a),null));JSONArray docs=ol.optJSONArray("docs");
     if(docs!=null)for(int i=0;i<docs.length()&&out.size()<15;i++){JSONObject d=docs.getJSONObject(i);JSONArray lang=d.optJSONArray("language");boolean eng=lang==null;if(lang!=null)for(int k=0;k<lang.length();k++)if(lang.optString(k).equals("eng"))eng=true;
      String key=norm(d.optString("title"));if(!eng||key.isEmpty()||owned.contains(key)||!seen.add(key))continue;JSONObject c=new JSONObject();c.put("title",d.optString("title"));JSONArray au=d.optJSONArray("author_name");c.put("author",au!=null&&au.length()>0?au.optString(0):a);if(d.has("cover_i"))c.put("cover","https://covers.openlibrary.org/b/id/"+d.optLong("cover_i")+"-M.jpg");c.put("why","Because you read/listen to "+a);out.add(c);}}catch(Exception e){}}
   h.post(()->{discLoading=false;discResults=out;discStatus=out.isEmpty()?"No new picks yet — add books/authors, then Discover learns your taste":out.size()+" pick(s) for you — tap ⭐ to wishlist";if(tab.equals("wish")){wishResults=out;wishStatus=discStatus;}render();});});}

 // ---------- Series / chapters / metadata cleanup (v1.1) ----------
 String fmtNo(double n){return n==Math.floor(n)?String.valueOf((int)n):String.valueOf(n);}
 int seriesCompare(JSONObject a,JSONObject b){String sa=a.optString("series"),sb=b.optString("series");if(sa.isEmpty()&&!sb.isEmpty())return 1;if(!sa.isEmpty()&&sb.isEmpty())return -1;int c=sa.compareToIgnoreCase(sb);if(c!=0)return c;double na=a.optDouble("seriesNo",0),nb=b.optDouble("seriesNo",0);c=Double.compare(na<=0?9999:na,nb<=0?9999:nb);if(c!=0)return c;return a.optString("title").compareToIgnoreCase(b.optString("title"));}
 String primaryAuthor(String a){if(a==null)return "";String x=a.trim();String[] parts=x.split("\\s+&\\s+|\\s+and\\s+(?=[A-Z])");if(parts.length>1&&parts[0].trim().split("\\s+").length>=2)return parts[0].trim();return x;}
 void detectSeries(JSONObject j){try{if(j.optBoolean("seriesManual"))return;String t=j.optString("title"),f=j.optString("file");String src=t+" "+f;
   java.util.regex.Matcher m;
   m=java.util.regex.Pattern.compile("(?i)\\(([^()#]+?)(?:,|\\s+#|\\s+book)\\s*#?(\\d+(?:\\.\\d+)?)\\)").matcher(src);
   if(m.find()&&m.group(1).trim().length()>2){j.put("series",cleanName(m.group(1)));j.put("seriesNo",Double.parseDouble(m.group(2)));return;}
   m=java.util.regex.Pattern.compile("(?i)^(.+?)\\s+(?:book|#)\\s*(\\d+(?:\\.\\d+)?)\\s*[-:]\\s*(.+)$").matcher(t);
   if(m.find()){j.put("series",cleanName(m.group(1)));j.put("seriesNo",Double.parseDouble(m.group(2)));return;}
   m=java.util.regex.Pattern.compile("(?i)\\bbook\\s+(\\d+(?:\\.\\d+)?)\\s+of\\s+(?:the\\s+)?(.+?)(?:\\s+series)?$").matcher(src);
   if(m.find()){j.put("series",cleanName(m.group(2)));j.put("seriesNo",Double.parseDouble(m.group(1)));return;}
   m=java.util.regex.Pattern.compile("(?i)^(.+?)\\s+#(\\d+(?:\\.\\d+)?)\\b").matcher(t);
   if(m.find()&&m.group(1).trim().split("\\s+").length>=2){j.put("series",cleanName(m.group(1)));j.put("seriesNo",Double.parseDouble(m.group(2)));return;}
  }catch(Exception e){}}
 void cleanExistingMetadata(){try{for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;
   String nt0=norm(j.optString("title")),na0=norm(j.optString("author"));
   if((nt0.equals("john steinbeck")&&na0.equals("cannery row"))||nt0.equals("cannery row")){j.put("title","Cannery Row");j.put("author","John Steinbeck");}
   else if(nt0.equals("the pearl")||nt0.equals("pearl")){j.put("title","The Pearl");j.put("author","John Steinbeck");}
   else if(nt0.contains("lord of the flies")){j.put("title","Lord of the Flies");j.put("author","William Golding");if(!j.optBoolean("coverIncluded")&&!j.optBoolean("fliesCoverV22")){j.put("cover","");j.put("fliesCoverV22",true);h.postDelayed(()->enrich(j),1200);}}
   else if(nt0.contains("andes survivors")||nt0.equals("alive")){j.put("title","Alive: The Story of the Andes Survivors");j.put("author","Piers Paul Read");}
   if(j.optString("cover").toLowerCase().contains("bookrags")){j.put("cover","");h.postDelayed(()->enrich(j),1200);}
   String a=j.optString("author");if(isBadAuthor(a))j.put("author","");else if(!a.isEmpty())j.put("author",primaryAuthor(a));
   String t=j.optString("title");String[] at=parseAuthorTitle(t);
    if(norm(t).equals("jd kirk")&&norm(j.optString("author")).equals("him")){j.put("title","Him");j.put("author","JD Kirk");detectSeries(j);continue;}
    if(!j.optString("file").isEmpty()){String[] fat=parseAuthorTitle(j.optString("file"));if(norm(t).equals(norm(fat[1]))&&norm(j.optString("author")).equals(norm(fat[0]))&&!fat[0].isEmpty()&&!fat[1].isEmpty()){j.put("title",fat[0]);j.put("author",fat[1]);detectSeries(j);continue;}}if(t.toLowerCase().contains("andes survivors")){j.put("title",at[0]);j.put("author",at[1]);detectSeries(j);continue;}
   if(t.toLowerCase().contains(" by ")&&at[0].length()<t.length()){j.put("title",at[0]);if(!at[1].isEmpty()&&(j.optString("author").isEmpty()||confidence(j.optString("author"),at[1])>=30))j.put("author",at[1]);}
   else j.put("title",cleanName(t));
   detectSeries(j);}save();}catch(Exception e){}}
 void editSeries(JSONObject j){Set<String> set=new TreeSet<>();for(int i=0;i<items.length();i++){JSONObject x=items.optJSONObject(i);if(x!=null&&!x.optString("series").isEmpty())set.add(x.optString("series"));}
  List<String> opts=new ArrayList<>(set);opts.add("＋ New series…");if(!j.optString("series").isEmpty())opts.add("✕ Remove from series");
  new AlertDialog.Builder(this).setTitle("📚 Series — "+j.optString("title")).setItems(opts.toArray(new String[0]),(d,w)->{String o=opts.get(w);
   if(o.startsWith("✕")){try{j.put("series","");j.put("seriesNo",0);j.put("seriesManual",true);save();tabViewCache.clear();render();}catch(Exception e){}return;}
   if(o.startsWith("＋")){EditText e=new EditText(this);e.setHint("Series name e.g. Dungeon Crawler Carl");new AlertDialog.Builder(this).setTitle("New series").setView(e).setPositiveButton("Next",(x,y)->seriesNumber(j,e.getText().toString().trim())).setNegativeButton("Cancel",null).show();}
   else seriesNumber(j,o);}).show();}
 void seriesNumber(JSONObject j,String series){if(series.isEmpty())return;EditText e=new EditText(this);e.setHint("Book number e.g. 2");e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);if(j.optDouble("seriesNo")>0)e.setText(fmtNo(j.optDouble("seriesNo")));
  new AlertDialog.Builder(this).setTitle(series+" — book #").setView(e).setPositiveButton("Save",(d,w)->{try{j.put("series",series);j.put("seriesNo",e.getText().toString().trim().isEmpty()?0:Double.parseDouble(e.getText().toString().trim()));j.put("seriesManual",true);save();tabViewCache.clear();render();toast("📚 "+series+(j.optDouble("seriesNo")>0?" · Book "+fmtNo(j.optDouble("seriesNo")):""));}catch(Exception ex){toast("Enter a number like 2");}}).setNegativeButton("Cancel",null).show();}
 void prefetchCovers(){coverEx.execute(()->{Set<String> seen=new HashSet<>();int n=0;for(int i=0;i<items.length()&&n<120;i++){JSONObject j=items.optJSONObject(i);if(j==null)continue;String c=https(j.optString("cover"));if(c.isEmpty()||!seen.add(c))continue;n++;try{File cf=new File(new File(getCacheDir(),"covers"),Integer.toHexString(c.hashCode())+".img");if(cf.exists()&&cf.length()>0)continue;byte[] data;if(c.startsWith("content:")||c.startsWith("file:")){try(InputStream in=getContentResolver().openInputStream(Uri.parse(c))){data=readAll(in);}}else{HttpURLConnection cn=(HttpURLConnection)new URL(c).openConnection();cn.setConnectTimeout(5000);cn.setReadTimeout(10000);cn.setRequestProperty("User-Agent","BookSwitch/1.1");try(InputStream in=cn.getInputStream()){data=readAll(in);}}Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length);if(b!=null){coverMem.put(c,b);cf.getParentFile().mkdirs();try(OutputStream o=new FileOutputStream(cf)){o.write(data);}}}catch(Exception e){}}});}
 long parseTimeMs(String s){try{s=s.trim();String[] p=s.split(":");long sec=0;for(String x:p)sec=sec*60+Long.parseLong(x.trim());return sec*1000;}catch(Exception e){return -1;}}
 JSONArray sortedChapters(JSONObject j){JSONArray ch=j.optJSONArray("chapters");if(ch==null)ch=new JSONArray();List<JSONObject> l=new ArrayList<>();for(int i=0;i<ch.length();i++)if(ch.optJSONObject(i)!=null)l.add(ch.optJSONObject(i));l.sort((a,b)->Long.compare(a.optLong("startMs"),b.optLong("startMs")));JSONArray o=new JSONArray();for(JSONObject x:l)o.put(x);try{j.put("chapters",o);}catch(Exception e){}return o;}
 void saveChapter(JSONObject j,String name,long startMs){try{JSONArray ch=sortedChapters(j);for(int i=0;i<ch.length();i++)if(Math.abs(ch.optJSONObject(i).optLong("startMs")-startMs)<1000){ch.optJSONObject(i).put("name",name);save();return;}JSONObject c=new JSONObject();c.put("name",name);c.put("startMs",startMs);ch.put(c);j.put("chapters",ch);sortedChapters(j);save();tabViewCache.clear();}catch(Exception e){}}
 void addChapterMarker(JSONObject j){long pos=(playing==j&&PlaybackService.instance!=null)?PlaybackService.instance.position():j.optLong("pos");EditText e=new EditText(this);e.setHint("Chapter name");e.setText("Chapter "+((j.optJSONArray("chapters")==null?0:j.optJSONArray("chapters").length())+1));
  new AlertDialog.Builder(this).setTitle("＋ Add chapter at "+fmt(pos)).setView(e).setPositiveButton("Save",(d,w)->{saveChapter(j,e.getText().toString().trim().isEmpty()?"Chapter":e.getText().toString().trim(),pos);toast("📑 Chapter saved at "+fmt(pos));}).setNegativeButton("Cancel",null).show();}
 void manageChapters(JSONObject j){JSONArray ch=sortedChapters(j);List<String> opts=new ArrayList<>();
  if(ch.length()>60)opts.add("⚠ "+ch.length()+" chapters — too many? Clear & re-run");
  opts.addAll(Arrays.asList("↻ Re-run chapter match (embedded / online)","🔍 Detect embedded chapters","🎙 Detect spoken chapters (silence scan)","⏸ Auto-split on long pauses","🌐 Online chapter lookup (Audnexus)","⏱ Auto-split every 15 min","⏱ Auto-split every 30 min","＋ Add chapter here (current position)","＋ Add chapter at typed time…","🌙 Auto-detect in background (overnight / charging + Wi-Fi): "+(sp.getBoolean("chapter_overnight",false)?"ON":"OFF"),"🗑 Delete a chapter…","✕ Clear all chapters"));
  int actionCount=opts.size();
  for(int i=0;i<ch.length();i++)opts.add(fmt(ch.optJSONObject(i).optLong("startMs"))+"  "+ch.optJSONObject(i).optString("name"));
  new AlertDialog.Builder(this).setTitle("📑 Manage chapters — "+j.optString("title")+" ("+ch.length()+")").setItems(opts.toArray(new String[0]),(d,w)->{String o=opts.get(w);
   if(w>=actionCount){int ci=w-actionCount;long st=ch.optJSONObject(ci).optLong("startMs");if(playing==j)svcSeekTo((int)st);else{try{j.put("pos",st);j.put("track",0);save();}catch(Exception e){}play(j,0);}}
   else if(o.contains("too many")){new AlertDialog.Builder(this).setTitle("Clear "+ch.length()+" chapters?").setMessage("Removes chapter markers only — the audiobook stays. Then re-runs embedded / online matching.").setPositiveButton("Clear & re-run",(x,y)->{try{j.put("chapters",new JSONArray());save();tabViewCache.clear();}catch(Exception e){}onlineChapterTried.remove(j.optString("id")+j.optString("title"));detectEmbeddedChapters(j);h.postDelayed(()->runOnlineChapters(j,j.optString("asin")),2500);}).setNegativeButton("Keep",null).show();}
   else if(o.contains("Delete a chapter")){if(ch.length()==0){toast("No chapters to delete");return;}String[] n=new String[ch.length()];for(int i=0;i<n.length;i++)n[i]=fmt(ch.optJSONObject(i).optLong("startMs"))+"  "+ch.optJSONObject(i).optString("name");new AlertDialog.Builder(this).setTitle("Delete which chapter?").setItems(n,(x,y)->{JSONArray nn=new JSONArray();for(int i=0;i<ch.length();i++)if(i!=y)nn.put(ch.optJSONObject(i));try{j.put("chapters",nn);save();tabViewCache.clear();toast("Chapter deleted");manageChapters(j);}catch(Exception e){}}).show();}
   else if(o.contains("Re-run chapter")){onlineChapterTried.remove(j.optString("id")+j.optString("title"));toast("↻ Re-running chapter match — embedded, then online…");detectEmbeddedChapters(j);h.postDelayed(()->runOnlineChapters(j,j.optString("asin")),2500);}
   else if(o.contains("Auto-detect in background")){boolean on=!sp.getBoolean("chapter_overnight",false);sp.edit().putBoolean("chapter_overnight",on).apply();toast(on?"🌙 Overnight chapter detection ON":"🌙 Overnight chapter detection OFF");if(on)queueOvernightChapters();}
   else if(o.contains("Detect embedded"))detectEmbeddedChapters(j);
   else if(o.contains("spoken chapters"))silenceChapterScan(j,true);
   else if(o.contains("long pauses"))silenceChapterScan(j,false);
   else if(o.contains("Online chapter"))onlineChapterLookup(j);
   else if(o.contains("15 min"))autoSplitChapters(j,15);
   else if(o.contains("30 min"))autoSplitChapters(j,30);
   else if(o.contains("current position"))addChapterMarker(j);
   else if(o.contains("typed time")){EditText e=new EditText(this);e.setHint("Time e.g. 1:23:45");new AlertDialog.Builder(this).setTitle("Chapter time").setView(e).setPositiveButton("Next",(x,y)->{long ms=parseTimeMs(e.getText().toString());if(ms<0){toast("Use mm:ss or hh:mm:ss");return;}EditText n=new EditText(this);n.setHint("Chapter name");new AlertDialog.Builder(this).setTitle("Chapter at "+fmt(ms)).setView(n).setPositiveButton("Save",(a2,b2)->{saveChapter(j,n.getText().toString().trim().isEmpty()?"Chapter":n.getText().toString().trim(),ms);toast("📑 Chapter saved");}).setNegativeButton("Cancel",null).show();}).setNegativeButton("Cancel",null).show();}
   else if(o.contains("Clear all")){new AlertDialog.Builder(this).setTitle("Clear all chapters?").setMessage(ch.length()+" markers will be removed. The audiobook stays.").setPositiveButton("Clear",(x,y)->{try{j.put("chapters",new JSONArray());save();tabViewCache.clear();toast("Chapters cleared");}catch(Exception e){}}).setNegativeButton("Keep",null).show();}}).show();}
 String[] chapterSource(JSONObject j){String uri=j.optString("uri"),auth=j.optString("auth"),local=j.optString("local");
  JSONArray tr=j.optJSONArray("tracks");if(tr!=null&&tr.length()==1){JSONObject t=tr.optJSONObject(0);if(t!=null){if(uri.isEmpty())uri=t.optString("uri");if(auth.isEmpty())auth=t.optString("auth");if(local.isEmpty())local=t.optString("local");}}
  return new String[]{uri,auth,local};}
 String cloudUrl(JSONObject j)throws Exception{String[] src=chapterSource(j);return resolveForPlay(j,src[0],src[1],"");}
 Map<String,String> streamHeaders(String auth){Map<String,String> hd=new HashMap<>();hd.put("User-Agent","BookSwitch/1.3 (Android)");String ba=pmBasicAuth(auth);if(ba.startsWith("Basic "))hd.put("Authorization",ba);return hd;}
 long durationMs(JSONObject j){if(playing==j&&PlaybackService.instance!=null&&PlaybackService.instance.duration()>0)return PlaybackService.instance.duration();if(j.optLong("dur")>0)return j.optLong("dur");
  MediaMetadataRetriever r=new MediaMetadataRetriever();
  try{String[] src=chapterSource(j);
   if(!src[2].isEmpty()&&new File(src[2]).exists())r.setDataSource(src[2]);
   else if(src[0].startsWith("content:")||src[0].startsWith("file:"))r.setDataSource(this,Uri.parse(src[0]));
   else{String u=cloudUrl(j);if(u.startsWith("file:")||u.startsWith("content:"))r.setDataSource(this,Uri.parse(u));else r.setDataSource(u,streamHeaders(src[1]));}
   String d=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);long dur=d==null?0:Long.parseLong(d);
   if(dur>0){try{j.put("dur",dur);save();}catch(Exception e){}}return dur;
  }catch(Exception e){return 0;}finally{try{r.release();}catch(Exception e){}}}
 void autoSplitChapters(JSONObject j,int mins){toast("Finding duration…");ex.execute(()->{long dur=durationMs(j);h.post(()->{if(dur<=0){toast("Couldn't read duration from cloud stream — check connection/Premiumize key, then try again");return;}try{JSONArray ch=new JSONArray();int n=1;for(long st=0;st<dur;st+=mins*60000L){JSONObject c=new JSONObject();c.put("name","Chapter "+n++);c.put("startMs",st);ch.put(c);}j.put("chapters",ch);save();tabViewCache.clear();toast("📑 "+ch.length()+" chapters created (every "+mins+" min)");}catch(Exception e){}});});}
 byte[] fetchRange(String u,String auth,String range,long cap)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();c.setConnectTimeout(8000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(true);
  for(Map.Entry<String,String> e:streamHeaders(auth).entrySet())c.setRequestProperty(e.getKey(),e.getValue());
  if(range!=null)c.setRequestProperty("Range",range);
  int code=c.getResponseCode();if(code>=400)throw new Exception("HTTP "+code+" reading cloud file header");
  try(InputStream in=c.getInputStream()){ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[65536];int n;while(o.size()<cap&&(n=in.read(b,0,(int)Math.min(b.length,cap-o.size())))>0)o.write(b,0,n);return o.toByteArray();}}
 void detectEmbeddedChapters(JSONObject j){toast("Detecting embedded chapters…");ex.execute(()->{List<Object[]> found=new ArrayList<>();String err="";
  try{String[] src=chapterSource(j);boolean local=(!src[2].isEmpty()&&new File(src[2]).exists())||src[0].startsWith("content:")||src[0].startsWith("file:");
   // Always probe duration first (cloud: retriever reads headers via range, not whole file)
   long dur=durationMs(j);
   if(local){byte[] data;try(InputStream in=openItem(j)){ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[65536];int n;long total=0;while((n=in.read(b))>0){o.write(b,0,n);total+=n;if(total>96L*1048576)break;}data=o.toByteArray();}
    found.addAll(parseChpl(data));if(found.isEmpty())found.addAll(parseId3Chap(data));}
   else{String u=cloudUrl(j);
    if(u.startsWith("file:")||u.startsWith("content:")){byte[] data;try(InputStream in=getContentResolver().openInputStream(Uri.parse(u))){ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[65536];int n;while(o.size()<96L*1048576&&(n=in.read(b))>0)o.write(b,0,n);data=o.toByteArray();}
     found.addAll(parseChpl(data));if(found.isEmpty())found.addAll(parseId3Chap(data));}
    else{
     // ID3 CHAP lives at file start; M4B chpl/moov often at end — range-fetch both ends only
     byte[] head=fetchRange(u,src[1],"bytes=0-8388607",8L*1048576);
     found.addAll(parseId3Chap(head));if(found.isEmpty())found.addAll(parseChpl(head));
     if(found.isEmpty()){try{byte[] tail=fetchRange(u,src[1],"bytes=-16777216",16L*1048576);found.addAll(parseChpl(tail));}catch(Exception e){}}
    }}
   if(found.isEmpty()&&dur<=0)err="couldn't read cloud file header — check connection/Premiumize key";
  }catch(Exception e){err=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
  final String fe=err;h.post(()->{if(found.isEmpty()){toast("No embedded chapters found"+(fe.isEmpty()?"":" ("+fe+")")+" — try Auto-split / Add marker");return;}try{JSONArray ch=new JSONArray();for(Object[] x:found){JSONObject c=new JSONObject();c.put("name",String.valueOf(x[0]));c.put("startMs",(Long)x[1]);ch.put(c);}j.put("chapters",ch);sortedChapters(j);save();tabViewCache.clear();toast("📑 "+ch.length()+" embedded chapters found ✓");}catch(Exception e){}});});}
 List<Object[]> parseChpl(byte[] d){List<Object[]> out=new ArrayList<>();for(int i=0;i+12<d.length;i++){if(d[i]=='c'&&d[i+1]=='h'&&d[i+2]=='p'&&d[i+3]=='l'){int p=i+4;int ver=d[p]&255;p+=4; // version+flags
   if(ver==1)p+=1; if(p+4>d.length)continue;long count=((d[p]&255L)<<24)|((d[p+1]&255L)<<16)|((d[p+2]&255L)<<8)|(d[p+3]&255L);p+=4;if(count<=0||count>2000)continue;List<Object[]> tmp=new ArrayList<>();boolean ok=true;
   for(long k=0;k<count;k++){if(p+9>d.length){ok=false;break;}long ts=0;for(int q=0;q<8;q++)ts=(ts<<8)|(d[p+q]&255L);p+=8;int len=d[p++]&255;if(p+len>d.length){ok=false;break;}String name=new String(d,p,len,StandardCharsets.UTF_8);p+=len;tmp.add(new Object[]{name,ts/10000});}
   if(ok&&!tmp.isEmpty())return tmp;}}return out;}
 List<Object[]> parseId3Chap(byte[] d){List<Object[]> out=new ArrayList<>();try{if(d.length<10||d[0]!='I'||d[1]!='D'||d[2]!='3')return out;int ver=d[3];int size=((d[6]&127)<<21)|((d[7]&127)<<14)|((d[8]&127)<<7)|(d[9]&127);int p=10,end=Math.min(d.length,10+size);
  while(p+10<=end){String id=new String(d,p,4,StandardCharsets.ISO_8859_1);long fsize;if(ver>=4)fsize=((d[p+4]&127L)<<21)|((d[p+5]&127L)<<14)|((d[p+6]&127L)<<7)|(d[p+7]&127L);else fsize=((d[p+4]&255L)<<24)|((d[p+5]&255L)<<16)|((d[p+6]&255L)<<8)|(d[p+7]&255L);p+=10;if(fsize<=0||p+fsize>end)break;
   if(id.equals("CHAP")){int q=p;while(q<p+fsize&&d[q]!=0)q++;q++;if(q+16<=p+fsize){long start=((d[q]&255L)<<24)|((d[q+1]&255L)<<16)|((d[q+2]&255L)<<8)|(d[q+3]&255L);int r=q+16;String name="Chapter "+(out.size()+1);
     while(r+10<=p+fsize){String sid=new String(d,r,4,StandardCharsets.ISO_8859_1);long ss;if(ver>=4)ss=((d[r+4]&127L)<<21)|((d[r+5]&127L)<<14)|((d[r+6]&127L)<<7)|(d[r+7]&127L);else ss=((d[r+4]&255L)<<24)|((d[r+5]&255L)<<16)|((d[r+6]&255L)<<8)|(d[r+7]&255L);r+=10;if(ss<=0||r+ss>p+fsize)break;if(sid.equals("TIT2")&&ss>1){int enc=d[r]&255;try{name=new String(d,r+1,(int)ss-1,enc==1?"UTF-16":enc==2?"UTF-16BE":enc==3?"UTF-8":"ISO-8859-1").replace("\0","").trim();}catch(Exception e){}}r+=ss;}
     out.add(new Object[]{name,start});}}
   p+=fsize;}}catch(Exception e){}return out;}
 void chapterNotify(String title,String text,int pct){try{NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);nm.createNotificationChannel(new NotificationChannel("chapters","Chapter detection",NotificationManager.IMPORTANCE_LOW));
  Notification.Builder b=new Notification.Builder(this,"chapters").setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(title).setContentText(text).setOngoing(pct<100);
  if(pct>=0&&pct<100)b.setProgress(100,pct,false);nm.notify(42,b.build());}catch(Exception e){}}
 boolean chargingWifi(){try{Intent bi=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));int st=bi==null?0:bi.getIntExtra(BatteryManager.EXTRA_STATUS,0);boolean ch=st==BatteryManager.BATTERY_STATUS_CHARGING||st==BatteryManager.BATTERY_STATUS_FULL;
  ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);NetworkInfo ni=cm==null?null:cm.getActiveNetworkInfo();boolean wifi=ni!=null&&ni.isConnected()&&ni.getType()==ConnectivityManager.TYPE_WIFI;return ch&&wifi;}catch(Exception e){return false;}}
 void queueOvernightChapters(){if(!sp.getBoolean("chapter_overnight",false))return;
  if(!chargingWifi()){toast("🌙 Queued — will run when charging + Wi-Fi (open BookSwitch then)");return;}
  List<JSONObject> todo=new ArrayList<>();for(int i=0;i<items.length();i++){JSONObject x=items.optJSONObject(i);if(x==null||!x.optString("kind").equals("audio"))continue;JSONArray tr=x.optJSONArray("tracks");JSONArray ch=x.optJSONArray("chapters");if((tr==null||tr.length()<=1)&&(ch==null||ch.length()<=1))todo.add(x);}
  if(todo.isEmpty()){toast("🌙 No single-file audiobooks need chapters");return;}
  toast("🌙 Background chapter detection: "+todo.size()+" book(s)");chapterNotify("BookSwitch chapter detection","Scanning "+todo.size()+" book(s) in background…",0);
  ex.execute(()->{for(JSONObject x:todo){if(!chargingWifi())break;h.post(()->runSilenceScan(x,true,2500,true));try{Thread.sleep(3000);}catch(Exception e){}}});}
 void silenceChapterScan(JSONObject j,boolean spoken){
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(20),dp(14),dp(20),dp(8));l.setBackgroundColor(0xFF18181B);
  TextView msg=tv("Minimum chapter length 4 minutes either way, so dramatic sentence pauses won't create hundreds of micro-chapters. Runs with a background notification — you can leave BookSwitch.",14,MUT,false);msg.setPadding(0,0,0,dp(14));l.addView(msg);
  AlertDialog dlg=new AlertDialog.Builder(this).setTitle(spoken?"🎙 Detect spoken chapters":"⏸ Auto-split on long pauses").setView(l).setNegativeButton("Cancel",null).create();
  Button std=btn("▶ Standard (2.5s pause)",v->{dlg.dismiss();chapterNotify("Detecting chapters — "+j.optString("title"),"Standard scan running in background…",0);runSilenceScan(j,spoken,2500,false);});
  std.setTextSize(16);GradientDrawableBg(std,ACC,16);l.addView(std,new LinearLayout.LayoutParams(-1,dp(54)));
  Button str=btn("▶ Strict (3.5s pause)",v->{dlg.dismiss();chapterNotify("Detecting chapters — "+j.optString("title"),"Strict scan running in background…",0);runSilenceScan(j,spoken,3500,false);});
  str.setTextSize(16);LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,dp(54));slp.topMargin=dp(10);l.addView(str,slp);
  dlg.show();}
 void silenceChapterScanOld(JSONObject j,boolean spoken){
  new AlertDialog.Builder(this).setTitle(spoken?"🎙 Detect spoken chapters":"⏸ Auto-split on long pauses")
   .setMessage(spoken?"Android SpeechRecognizer listens to the microphone — it can't transcribe an audiobook file directly, so BookSwitch does the honest on-device equivalent: it decodes the audio and finds long pauses (2.5–3.5s) followed by speech, which is where narrators usually announce “Chapter One”, “Prologue” etc.\n\nMarkers are candidates — check/rename them in Manage chapters. Scanning a long cloud book streams/decodes it and can take a while; progress shows and you can cancel."
    :"Decodes the audio on-device and creates a marker after each long pause (2.5–3.5s), at least 4 minutes apart. Progress shows and you can cancel.")
   .setPositiveButton("Start scan",(d,w)->runSilenceScan(j,spoken,2500,false)).setNegativeButton("Cancel",null).show();}
 void runSilenceScan(JSONObject j,boolean spoken,long pauseMs,boolean background){
  chapterScanCancel=false;
  chapterScanning=true;
  h.post(()->{if(scanBanner!=null){scanBanner.setText("🎙 Chapter scan 0% — "+j.optString("title")+" (tap to cancel)");scanBanner.setVisibility(View.VISIBLE);scanBanner.setOnClickListener(v->{chapterScanCancel=true;toast("Cancelling chapter scan…");});}});
  toast("🎙 Chapter scan running in background — keep using BookSwitch");
  ex.execute(()->{List<Long> cand=new ArrayList<>();cand.add(0L);String err="";
   MediaExtractor ex2=new MediaExtractor();MediaCodec codec=null;
   try{String[] src=chapterSource(j);long durMs=durationMs(j);
    if(!src[2].isEmpty()&&new File(src[2]).exists())ex2.setDataSource(src[2]);
    else if(src[0].startsWith("content:")||src[0].startsWith("file:"))ex2.setDataSource(this,Uri.parse(src[0]),null);
    else{String u=cloudUrl(j);if(u.startsWith("content:")||u.startsWith("file:"))ex2.setDataSource(this,Uri.parse(u),null);else ex2.setDataSource(u,streamHeaders(src[1]));}
    int track=-1;MediaFormat fmt=null;
    for(int i=0;i<ex2.getTrackCount();i++){MediaFormat f=ex2.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){track=i;fmt=f;break;}}
    if(track<0)throw new Exception("no audio track found");
    ex2.selectTrack(track);
    if(durMs<=0&&fmt.containsKey(MediaFormat.KEY_DURATION))durMs=fmt.getLong(MediaFormat.KEY_DURATION)/1000;
    codec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
    codec.configure(fmt,null,null,0);codec.start();
    MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();boolean inputDone=false,outputDone=false;
    long silenceStart=-1,lastCand=0,lastUi=0;int speechRun=0;
    long minGap=240000;
    while(!outputDone&&!chapterScanCancel){
     if(!inputDone){int inIdx=codec.dequeueInputBuffer(10000);
      if(inIdx>=0){java.nio.ByteBuffer in=codec.getInputBuffer(inIdx);int size=ex2.readSampleData(in,0);
       if(size<0){codec.queueInputBuffer(inIdx,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;}
       else{codec.queueInputBuffer(inIdx,0,size,ex2.getSampleTime(),0);ex2.advance();}}}
     int outIdx=codec.dequeueOutputBuffer(info,10000);
     if(outIdx>=0){
      if(info.size>0){java.nio.ByteBuffer out=codec.getOutputBuffer(outIdx);out.position(info.offset);out.limit(info.offset+info.size);
       double sum=0;int n=0;
       while(out.remaining()>=2){short v=out.getShort();double x=v/32768.0;sum+=x*x;n++;}
       double rms=n>0?Math.sqrt(sum/n):0;long tMs=info.presentationTimeUs/1000;
       if(rms<0.012){if(silenceStart<0)silenceStart=tMs;speechRun=0;}
       else if(rms>0.035){speechRun++;
        if(silenceStart>=0&&tMs-silenceStart>=pauseMs&&speechRun>=2){
         if(tMs-lastCand>=minGap&&tMs>5000){cand.add(tMs);lastCand=tMs;}
         silenceStart=-1;}}
       else speechRun=0;
       if(durMs>0&&tMs-lastUi>5000){lastUi=tMs;int pct=(int)Math.min(100,tMs*100/durMs);int found=cand.size();
        h.post(()->{if(scanBanner!=null){scanBanner.setText("🎙 Chapter scan "+pct+"% · "+found+" candidate(s) — "+j.optString("title")+" (tap to cancel)");scanBanner.setVisibility(View.VISIBLE);}chapterNotify("Detecting chapters — "+j.optString("title"),pct+"% · "+found+" candidate(s)",pct);});}}
      codec.releaseOutputBuffer(outIdx,false);
      if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)outputDone=true;}}
   }catch(Exception e){err=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
   finally{try{if(codec!=null){codec.stop();codec.release();}}catch(Exception e){}try{ex2.release();}catch(Exception e){}}
   final String fe=err;final boolean cancelled=chapterScanCancel;
   h.post(()->{chapterScanning=false;if(scanBanner!=null&&!scanning){scanBanner.setVisibility(View.GONE);scanBanner.setOnClickListener(null);}chapterNotify("Detecting chapters — "+j.optString("title"),chapterScanCancel?"Cancelled":"Scan finished",100);
    if(cancelled){toast("Chapter scan cancelled");return;}
    if(!fe.isEmpty()&&cand.size()<=1){toast("Chapter scan failed: "+fe+" — try Download offline, then scan");return;}
    if(cand.size()<=1){toast("No long pauses found — try embedded/equal split/manual markers");return;}
     StringBuilder pv=new StringBuilder();for(int i=0;i<cand.size()&&i<40;i++)pv.append(i+1).append(". ").append(fmt(cand.get(i))).append("\n");if(cand.size()>40)pv.append("… +").append(cand.size()-40).append(" more\n");
     new AlertDialog.Builder(this).setTitle("📑 Preview — "+cand.size()+" chapters").setMessage(pv.toString()+"\nApply, or discard and try Strict sensitivity. Saved chapters are preserved on rescan.")
     .setPositiveButton("Apply chapters",(d,w)->{try{JSONArray ch=new JSONArray();
       for(int i=0;i<cand.size();i++){JSONObject c=new JSONObject();c.put("name","Chapter "+(i+1));c.put("startMs",cand.get(i));ch.put(c);}
       j.put("chapters",ch);sortedChapters(j);save();tabViewCache.clear();nowViewCache=null;toast("📑 "+ch.length()+" chapters applied ✓ — tap Chapters in the player");if(playing==j)queue();}catch(Exception e){}})
     .setNegativeButton("Discard — retry options",(d,w)->manageChapters(j)).show();});});}
 void onlineChapterLookup(JSONObject j){
  EditText e=new EditText(this);e.setHint("Audible ASIN (optional — blank searches title/author)");e.setText(j.optString("asin"));
  new AlertDialog.Builder(this).setTitle("🌐 Online chapter lookup")
   .setMessage("Looks up chapter timings from Audnexus (Audible-derived). Blank searches Audible by title/author first. Editions can differ — timings are checked against your file's duration where known.")
   .setView(e).setPositiveButton("Look up",(d,w)->runOnlineChapters(j,e.getText().toString().trim())).setNegativeButton("Cancel",null).show();}
 void autoOnlineChapters(JSONObject j){try{if(j==null||!j.optString("kind").equals("audio"))return;JSONArray tr=j.optJSONArray("tracks");if(tr!=null&&tr.length()>1)return;JSONArray ch=j.optJSONArray("chapters");if(ch!=null&&ch.length()>1)return;String id=j.optString("id")+j.optString("title");if(!onlineChapterTried.add(id))return;runOnlineChapters(j,j.optString("asin"),true);}catch(Exception e){}}
 void runOnlineChapters(JSONObject j,String asinIn){runOnlineChapters(j,asinIn,false);}
 void runOnlineChapters(JSONObject j,String asinIn,boolean auto){if(!auto)toast("Looking up chapters online…");
  ex.execute(()->{String err="";JSONArray found=null;String usedAsin=asinIn;
   try{if(usedAsin.isEmpty()){
     String[] hosts={"https://api.audible.co.uk","https://api.audible.com"};
     int bestScore=0;
     for(String host:hosts){try{String u=host+"/1.0/catalog/products?num_results=10&products_sort_by=Relevance&title="+esc(cleanName(j.optString("title")))+(j.optString("author").isEmpty()?"":"&author="+esc(primaryAuthor(j.optString("author"))))+"&response_groups=product_attrs,contributors";
       JSONObject r=new JSONObject(http(u,null));JSONArray prods=r.optJSONArray("products");
       if(prods!=null)for(int i=0;i<prods.length();i++){JSONObject pr=prods.getJSONObject(i);
        String auth="";JSONArray au=pr.optJSONArray("authors");if(au!=null&&au.length()>0)auth=au.optJSONObject(0).optString("name");
        int sc=confidence(pairNorm(j.optString("title")),pairNorm(pr.optString("title")));
        if(!j.optString("author").isEmpty()&&!auth.isEmpty())sc=(sc*2+confidence(j.optString("author"),auth))/3;
        if(sc>bestScore&&!pr.optString("asin").isEmpty()){bestScore=sc;usedAsin=pr.optString("asin");}}
       if(bestScore>=80)break;}catch(Exception e){}}
     if(usedAsin.isEmpty()||bestScore<60){try{String resp=http("https://api.audnex.us/books?title="+esc(cleanName(j.optString("title")))+"&author="+esc(primaryAuthor(j.optString("author"))),null);
      java.util.regex.Matcher am=java.util.regex.Pattern.compile("\"asin\"\\s*:\\s*\"([A-Z0-9]{10})\"").matcher(resp);if(am.find())usedAsin=am.group(1);}catch(Exception e){}}
     if(usedAsin.isEmpty())throw new Exception("no confident Audible match — enter the ASIN manually");}
    for(String region:new String[]{"uk","us"}){try{
      JSONObject r=new JSONObject(http("https://api.audnex.us/books/"+esc(usedAsin)+"/chapters?region="+region,null));
      JSONArray chs=r.optJSONArray("chapters");if(chs==null||chs.length()==0)continue;
      found=new JSONArray();
      for(int i=0;i<chs.length();i++){JSONObject c=chs.getJSONObject(i);JSONObject o=new JSONObject();
       o.put("name",c.optString("title","Chapter "+(i+1)));
       long st=c.has("start_offset_ms")?c.optLong("start_offset_ms"):c.optLong("startOffsetMs",c.optLong("start_ms"));
       o.put("startMs",st);found.put(o);}
      break;}catch(Exception e){err=e.getMessage()==null?"":e.getMessage();}}
    if(found==null||found.length()==0)throw new Exception("Audnexus returned no chapters for ASIN "+usedAsin+(err.isEmpty()?"":" ("+err+")"));
   }catch(Exception e){err=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
   final JSONArray ff=found;final String fe=err,fa=usedAsin;
   h.post(()->{if(ff==null){if(!auto)toast("Online lookup failed: "+fe);return;}
    try{j.put("asin",fa);j.put("chapters",ff);sortedChapters(j);save();tabViewCache.clear();
     toast("📑 "+ff.length()+" chapters from Audnexus ✓");}catch(Exception e){}});});}
 // ---------- Settings / backup ----------
 String csvEsc(String x){return "\""+x.replace("\"","\"\"")+"\"";}
 String trackingCsv(){StringBuilder b=new StringBuilder("Title,Author,My Rating,Exclusive Shelf,BookSwitch Kind,Library\n");
  for(int i=0;i<items.length();i++){JSONObject j=items.optJSONObject(i);if(j!=null)b.append(csvEsc(j.optString("title"))).append(",").append(csvEsc(j.optString("author"))).append(",").append(j.optInt("rating")).append(",").append(csvEsc(j.optString("status","to-read"))).append(",").append(j.optString("kind")).append(",").append(csvEsc(j.optString("library"))).append("\n");}
  for(int i=0;i<wish.length();i++){JSONObject j=wish.optJSONObject(i);if(j!=null)b.append(csvEsc(j.optString("title"))).append(",").append(csvEsc(j.optString("author"))).append(",0,to-read,wishlist,\n");}
  return b.toString();}
 void importCsv(String csv){String[] lines=csv.split("\n");for(int i=1;i<lines.length;i++){String[] c=lines[i].split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");if(c.length<2)continue;String t=c[0].replace("\"","").trim(),a=c.length>1?c[1].replace("\"","").trim():"";if(t.isEmpty())continue;try{JSONObject j=new JSONObject();j.put("title",t);j.put("author",a);j.put("why","Imported tracking");wish.put(j);}catch(Exception e){}}save();}
 String backupJson(){try{JSONObject b=new JSONObject();b.put("app","BookSwitch");b.put("version","1.9.0");b.put("items",items);b.put("wish",wish);
  b.put("custom_search",customSearch());b.put("profiles",new JSONArray(sp.getString("profiles","[]")));
  b.put("theme",sp.getString("theme","pink"));b.put("conf_thresh",sp.getInt("conf_thresh",70));b.put("supporter",isSupporter());
  b.put("reader_fs",sp.getInt("reader_fs",18));b.put("reader_mode",sp.getInt("reader_mode",0));
  b.put("skip_back",sp.getInt("skip_back",15));b.put("skip_fwd",sp.getInt("skip_fwd",30));b.put("speed",(double)sp.getFloat("speed",1f));
  // sources (folder choices, no passwords/keys)
  JSONObject src=new JSONObject();for(Map.Entry<String,?> e:sp.getAll().entrySet())if(e.getKey().startsWith("tree_")||e.getKey().startsWith("dav_folder"))src.put(e.getKey(),String.valueOf(e.getValue()));b.put("sources",src);
  return b.toString(2);}catch(Exception e){return"{}";}}
 void restore(String s)throws Exception{JSONObject b=new JSONObject(s);items=b.optJSONArray("items");if(items==null)items=new JSONArray();wish=b.optJSONArray("wish");if(wish==null)wish=new JSONArray();
  SharedPreferences.Editor ed=sp.edit();
  if(b.has("custom_search"))ed.putString("custom_search",b.optJSONArray("custom_search").toString());
  if(b.has("profiles"))ed.putString("profiles",b.optJSONArray("profiles").toString());
  ed.putString("theme",b.optString("theme","pink"));ed.putInt("conf_thresh",b.optInt("conf_thresh",70));/* supporter entitlement never restored from backup */
  ed.putInt("reader_fs",b.optInt("reader_fs",18));ed.putInt("reader_mode",b.optInt("reader_mode",0));
  ed.putInt("skip_back",b.optInt("skip_back",15));ed.putInt("skip_fwd",b.optInt("skip_fwd",30));ed.putFloat("speed",(float)b.optDouble("speed",1));
  JSONObject src=b.optJSONObject("sources");if(src!=null){Iterator<String> it=src.keys();while(it.hasNext()){String k=it.next();ed.putString(k,src.optString(k));}}
  ed.apply();theme();tabViewCache.clear();nowViewCache=null;save();}
 void hardcoverCheck(){String tok=sp.getString("hardcover_token","").trim();if(tok.isEmpty()){toast("No Hardcover token saved");return;}
  ex.execute(()->{try{HttpURLConnection c=(HttpURLConnection)new URL("https://api.hardcover.app/v1/graphql").openConnection();c.setRequestMethod("POST");c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Authorization","Bearer "+tok);c.setDoOutput(true);
   c.getOutputStream().write("{\"query\":\"query { me { id username } }\"}".getBytes(StandardCharsets.UTF_8));
   int code=c.getResponseCode();String body=new String(readAll(code<400?c.getInputStream():c.getErrorStream()),StandardCharsets.UTF_8);
   h.post(()->toast(code<400&&body.contains("username")?"Hardcover connected ✓ tracking sync ready":"Hardcover check HTTP "+code+" — token saved, check it in Hardcover settings"));}
  catch(Exception e){h.post(()->toast("Hardcover check failed — token saved on phone"));}});}
 void settings(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),dp(8),dp(16),dp(8));
  l.setBackgroundColor(0xFF18181B);TextView ver=tv("BookSwitch v2.2.0"+(isSupporter()?" ★ Supporter":""),18,INK,true);
  ver.setOnClickListener(v->{versionTaps++;if(versionTaps>=7){versionTaps=0;devPin();}});l.addView(ver);
  l.addView(tv("Your go-to read / listen / store / discover app. Free core, no ads, no account. Cloud folders are your backup — books never lost.",13,MUT,false));
  l.addView(tv("Appearance & library",15,ACC,true));l.addView(btn("🎨 Theme: "+sp.getString("theme","pink"),v->{String[] t={"pink","original","paper","gold","awdible","smarty","neon"};
   new AlertDialog.Builder(this).setTitle("Theme — free full functionality, ★ supporter beauties").setItems(new String[]{"Switch Pink (default, free)","Switch Original (free)","Paper (free)","★ Tile Gold","★ Aw-dible Amber (Audible-inspired)","★ Smartypants Slate (Smart AudioBook-inspired)","★ Tile Neon"},(d,w)->{
    if(w>=3&&!isSupporter()){toast("★ Supporter theme — all features stay free; donate to unlock beauties");return;}
    sp.edit().putString("theme",t[w]).apply();theme();recreate();toast("Theme applied");}).show();}));
  l.addView(tv("Metadata auto-match confidence: "+sp.getInt("conf_thresh",70)+"% (below this, long-press an item to pick manually)",13,INK,false));
  SeekBar sb=new SeekBar(this);sb.setMax(100);sb.setProgress(sp.getInt("conf_thresh",70));sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){sp.edit().putInt("conf_thresh",p).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){toast("Threshold "+sp.getInt("conf_thresh",70)+"%");}});l.addView(sb);
  l.addView(tv("🔎 Custom search URLs — your own wishlist search buttons"+(customSearch().length()==0?" (none added yet)":": "+customNames()),14,INK,true));
  Button csb=btn(customSearch().length()==0?"＋ Add a custom search URL":"✏ Add / edit custom search URLs ("+customSearch().length()+")",v->customSearchSettings());csb.setTextColor(0xFFFFFFFF);bgStroke(csb,ACC,999,ACC);csb.setTextSize(15);l.addView(csb,new LinearLayout.LayoutParams(-1,dp(50)));
  l.addView(tv("Profiles, sources & setup",15,ACC,true));l.addView(btn("👤 Profile: "+sp.getString("profile","All libraries"),v->profilePick()));l.addView(btn("🔌 Connections — Premiumize / Drive / local (modify / remove)",v->sources()));l.addView(btn("☁ Sources & tutorials",v->sources()));l.addView(btn("🧲 Premiumize cloud download help",v->premiumizeHelp()));
  l.addView(btn("💬 Discord community",v->open("https://discord.gg/34TxsYAbqy")));
  l.addView(btn("☕ Support development",v->open("https://buymeacoffee.com/castswitch")));
  l.addView(btn(isSupporter()?"★ Supporter unlocked":"★ Supporter — locked (Google Play Billing)",v->{
   if(isSupporter()){toast("★ Supporter active — thank you");return;}
   new AlertDialog.Builder(this).setTitle("★ Supporter").setMessage("Supporter themes/perks unlock only with a verified Google Play purchase/subscription (BillingClient queryPurchasesAsync + launchBillingFlow) once BookSwitch is published on Google Play with a supporter product.\n\nThis private APK has no Play product to verify, so it stays honestly locked — tapping donate / Buy Me a Coffee does not unlock it. All core features stay free.\n\nTesters: tap the version number in Settings 7 times for the tester PIN.")
    .setPositiveButton("Restore purchase", (d,w)->toast("No Google Play entitlement found on this install"))
    .setNeutralButton("Buy Me a Coffee", (d,w)->open("https://buymeacoffee.com/castswitch"))
    .setNegativeButton("Close",null).show();}));
  l.addView(btn("🐛 Report a bug (everyone)",v->open("https://discord.gg/34TxsYAbqy")));
  l.addView(tv("Backup & tracking",15,ACC,true));l.addView(tv("Backup includes library, series, bookmarks/highlights, custom chapters, progress, custom search URLs, sources (no passwords).",12,MUT,false));l.addView(btn("⬆ Export backup (JSON)",v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"bookswitch-backup.json");startActivityForResult(i,20);}));
  l.addView(btn("⬇ Import backup (JSON)",v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startActivityForResult(i,21);}));
  l.addView(btn("📚 Export tracking CSV (Goodreads format)",v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/csv");i.putExtra(Intent.EXTRA_TITLE,"bookswitch-tracking.csv");startActivityForResult(i,22);}));
  l.addView(btn("📚 Import Goodreads/Hardcover CSV",v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startActivityForResult(i,23);}));
  l.addView(btn("🔑 Hardcover API token — save & sync check",v->{EditText e=new EditText(this);e.setHint("Paste token — stored on phone only");e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);e.setText(sp.getString("hardcover_token",""));new AlertDialog.Builder(this).setTitle("Hardcover API").setMessage("Optional. BookSwitch tracking works without it; token saved for future sync. Get one from Hardcover account/API settings.").setView(e).setPositiveButton("Save",(d,w)->{sp.edit().putString("hardcover_token",e.getText().toString()).apply();toast("Token saved — checking Hardcover…");hardcoverCheck();}).setNegativeButton("Cancel",null).show();}));
  l.addView(tv("Copyright: BookSwitch hosts nothing. Only download/stream content you own or that's public-domain/free. Support authors.",12,MUT,false));
  for(int i=0;i<l.getChildCount();i++){View v=l.getChildAt(i);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));if(v instanceof Button)lp.height=dp(50);v.setLayoutParams(lp);}
  ScrollView sv=new ScrollView(this);sv.addView(l);new AlertDialog.Builder(this).setTitle("Settings").setView(sv).setPositiveButton("Done",null).show();}
 public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c);nowViewCache=null;nowBuiltKey="";tabViewCache.clear();if(tab.equals("now"))render();else scheduleRender();}
 protected void onPause(){super.onPause();save();}
}
