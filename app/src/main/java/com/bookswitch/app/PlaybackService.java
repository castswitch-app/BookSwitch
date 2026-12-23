package com.bookswitch.app;
import android.app.*;import android.content.*;import android.graphics.*;import android.media.*;import android.media.session.*;import android.media.browse.*;import android.net.Uri;import android.os.*;import android.service.media.*;
import java.io.*;import java.net.URL;import java.util.*;
public class PlaybackService extends MediaBrowserService{
 public static PlaybackService instance;
 MediaPlayer mp; MediaSession session; ArrayList<String> uris=new ArrayList<>(),names=new ArrayList<>(),auths=new ArrayList<>();
 public int track=0; public volatile boolean buffering=false; public volatile String error=""; int playGen=0; android.os.Handler hh=new android.os.Handler(android.os.Looper.getMainLooper()); String title="",author="",cover="",id=""; Bitmap art; float speed=1f; int pendingPos=0; volatile boolean prepared=false,wantPlay=false; long pausedAt=0; double fracInTrack=0;
 public void onCreate(){super.onCreate();instance=this;
  NotificationChannel ch=new NotificationChannel("playback","Audiobook playback",NotificationManager.IMPORTANCE_LOW);
  ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
  session=new MediaSession(this,"BookSwitch");setSessionToken(session.getSessionToken());
  session.setCallback(new MediaSession.Callback(){
   public void onPlay(){resume();}
   public void onPause(){pause();}
   public void onStop(){pause();}
   public void onSeekTo(long p){seekToSafe((int)p);update();}
   public void onSkipToNext(){next();}
   public void onSkipToPrevious(){prev();}
   public void onFastForward(){seekRel(getSharedPreferences("bookswitch",0).getInt("skip_fwd",30)*1000);}
   public void onRewind(){seekRel(-getSharedPreferences("bookswitch",0).getInt("skip_back",15)*1000);}
  });session.setActive(true);}
 public int onStartCommand(Intent i,int flags,int startId){
  if(i==null)return START_STICKY;String a=i.getAction();if(a==null)a="";
  try{
   if(a.equals("play")){id=i.getStringExtra("id");title=i.getStringExtra("title");author=i.getStringExtra("author");cover=i.getStringExtra("cover");
    uris=i.getStringArrayListExtra("uris");names=i.getStringArrayListExtra("names");auths=i.getStringArrayListExtra("auths");if(uris==null)uris=new ArrayList<>();if(names==null)names=new ArrayList<>();if(auths==null)auths=new ArrayList<>();for(int k=0;k<uris.size();k++)if(uris.get(k)==null)uris.set(k,"");while(names.size()<uris.size())names.add("Chapter "+(names.size()+1));while(auths.size()<uris.size())auths.add("");
    track=i.getIntExtra("track",0);pendingPos=i.getIntExtra("pos",0);fracInTrack=i.getDoubleExtra("fracInTrack",0);speed=i.getFloatExtra("speed",1f);
    loadArt();startTrack(track);}
   else if(a.equals("prewarm")){int t=i.getIntExtra("track",-1);String u=i.getStringExtra("uri");if(t>=0&&t<uris.size()&&u!=null)uris.set(t,u);}
   else if(a.equals("toggle")){if(isPlaying())pause();else resume();}
   else if(a.equals("pause"))pause();
   else if(a.equals("next"))next();
   else if(a.equals("prev"))prev();
   else if(a.equals("track"))startTrack(i.getIntExtra("track",0));
   else if(a.equals("seek")){seekToSafe(i.getIntExtra("ms",0));update();}
   else if(a.equals("seekrel"))seekRel(i.getIntExtra("ms",0));
   else if(a.equals("rewind"))seekRel(-getSharedPreferences("bookswitch",0).getInt("skip_back",15)*1000);
   else if(a.equals("forward"))seekRel(getSharedPreferences("bookswitch",0).getInt("skip_fwd",30)*1000);
   else if(a.equals("volume")){try{if(mp!=null&&prepared)mp.setVolume(i.getFloatExtra("vol",1f),i.getFloatExtra("vol",1f));}catch(Exception e){}}
   else if(a.equals("speed")){speed=i.getFloatExtra("speed",1f);applySpeed();update();}
  }catch(Exception e){}
  return START_STICKY;}
 void loadArt(){art=null;if(cover==null||cover.isEmpty())return;
  new Thread(()->{try{byte[] d;if(cover.startsWith("content:")||cover.startsWith("file:")){try(InputStream in=getContentResolver().openInputStream(Uri.parse(cover))){d=readAll(in);}}
   else{try(InputStream in=new URL(cover).openStream()){d=readAll(in);}}
   art=BitmapFactory.decodeByteArray(d,0,d.length);update();}catch(Exception e){}}).start();}
 byte[] readAll(InputStream in)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))>0)o.write(b,0,n);return o.toByteArray();}
 String pmResolveSvc(String itemId,String apikey)throws Exception{String u="https://www.premiumize.me/api/item/details?id="+java.net.URLEncoder.encode(itemId,"UTF-8")+"&apikey="+java.net.URLEncoder.encode(apikey,"UTF-8");
  java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(u).openConnection();c.setRequestProperty("User-Agent","BookSwitch/0.9 (Android)");c.setConnectTimeout(5000);c.setReadTimeout(10000);
  int code=c.getResponseCode();java.io.InputStream is=code<400?c.getInputStream():c.getErrorStream();String body=is==null?"":new String(readAll(is),java.nio.charset.StandardCharsets.UTF_8);if(code>=400)throw new Exception("Premiumize HTTP "+code+" resolving stream");
  org.json.JSONObject j=new org.json.JSONObject(body);
  // link first: stream_link only for transcoded video; mp3/m4b/epub/pdf use link
  String link=j.optString("link");if(link.isEmpty()||link.equals("null"))link=j.optString("stream_link");if(link.isEmpty()||link.equals("null"))link=j.optString("url");
  if(link.startsWith("//"))link="https:"+link;
  if(!link.startsWith("https://")&&!link.startsWith("http://")){String fn=j.optString("name");if(!fn.isEmpty())link="https://webdav.premiumize.me/"+Uri.encode(fn);else throw new Exception("Premiumize gave no https link");}
  return link;}
 void startTrack(int t){if(uris.isEmpty())return;track=Math.max(0,Math.min(t,uris.size()-1));buffering=true;prepared=false;wantPlay=true;error="";int gen=++playGen;update();
  hh.postDelayed(()->{if(gen==playGen&&buffering&&!prepared&&!isPlaying()){buffering=false;prepared=false;wantPlay=false;error="Stream timed out — check connection / Premiumize key, or download offline";try{if(mp!=null)mp.release();}catch(Exception e){}mp=null;update();android.widget.Toast.makeText(this,error,android.widget.Toast.LENGTH_LONG).show();}},20000);
  String raw=track<uris.size()?uris.get(track):null;if(raw==null||raw.trim().isEmpty()||raw.equals("null")){buffering=false;error="Stream failed: no stream address saved - rescan folder";update();android.widget.Toast.makeText(this,error,android.widget.Toast.LENGTH_LONG).show();return;}
  if(raw.startsWith("premiumize://")){String auth=track<auths.size()?auths.get(track):"";int tt=track;
   new Thread(()->{try{String link=pmResolveSvc(raw.substring(13),auth.replace("pm:",""));uris.set(tt,link);new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(track==tt)startTrack(tt);});}catch(Exception e){buffering=false;prepared=false;wantPlay=false;error="Stream failed: "+(e.getMessage()==null?"could not resolve Premiumize link":e.getMessage());update();hh.post(()->android.widget.Toast.makeText(this,error,android.widget.Toast.LENGTH_LONG).show());}}).start();return;}
  try{if(mp!=null){try{mp.reset();}catch(Exception e){}mp.release();}mp=null;prepared=false;mp=new MediaPlayer();
   mp.setAudioAttributes(new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setUsage(AudioAttributes.USAGE_MEDIA).build());
   String u=raw.trim();Map<String,String> hd=new HashMap<>();hd.put("User-Agent","BookSwitch/0.6");hd.put("Range","bytes=0-");
   String auth=track<auths.size()?auths.get(track):"";
   if(auth!=null&&auth.startsWith("Basic "))hd.put("Authorization",auth);
   else if(auth!=null&&auth.startsWith("pm:")&&u.contains("webdav.premiumize.me")){String user=getSharedPreferences("bookswitch",0).getString("dav_user","");if(!user.isEmpty())hd.put("Authorization","Basic "+android.util.Base64.encodeToString((user+":"+auth.substring(3)).getBytes(java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.NO_WRAP));}
   if(u.startsWith("file:")){String path=Uri.parse(u).getPath();java.io.File lf=path==null?null:new java.io.File(path);if(lf==null||!lf.exists()||lf.length()==0)throw new Exception("offline file missing/empty - streaming address needed, rescan/re-download");mp.setDataSource(this,Uri.parse(u));}else if(u.startsWith("content:"))mp.setDataSource(this,Uri.parse(u));else if(u.startsWith("https://")||u.startsWith("http://"))mp.setDataSource(this,Uri.parse(u),hd);else throw new Exception("not a valid https stream link - rescan folder");
   mp.setOnPreparedListener(m->{if(gen!=playGen)return;prepared=true;buffering=false;error="";int pos=pendingPos;try{if(fracInTrack>0)pos=(int)(fracInTrack*m.getDuration());}catch(Exception e){}pendingPos=0;fracInTrack=0;applySpeed();try{if(pos>0)m.seekTo(pos);}catch(Exception e){}if(wantPlay){try{m.start();}catch(Exception e){error="Playback start failed — tap Play to retry";}}update();});
   mp.setOnCompletionListener(m->{prepared=false;wantPlay=false;savePos();if(track<uris.size()-1){pendingPos=0;startTrack(track+1);}else update();});
   mp.setOnErrorListener((m,w,e)->{if(gen!=playGen)return true;buffering=false;prepared=false;wantPlay=false;error=(w==-38)?"Playback interrupted — tap Play to retry":"Playback error ("+w+"/"+e+") — stream may have expired; tap Play to retry or download offline";update();android.widget.Toast.makeText(this,error,android.widget.Toast.LENGTH_LONG).show();return true;});
   mp.setOnInfoListener((m,w,e)->{if(w==MediaPlayer.MEDIA_INFO_BUFFERING_START)buffering=true;if(w==MediaPlayer.MEDIA_INFO_BUFFERING_END)buffering=false;update();return true;});mp.prepareAsync();update();
  }catch(Exception e){buffering=false;error="Stream failed: "+(e.getMessage()==null?e.getClass().getSimpleName()+" opening stream":e.getMessage());update();}}
 void applySpeed(){try{if(mp!=null&&prepared)mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(speed).setPitch(1f));}catch(Exception e){}}
 void resume(){error="";wantPlay=true;if(mp!=null&&prepared){try{if(pausedAt>0&&System.currentTimeMillis()-pausedAt>30000)mp.seekTo(Math.max(0,position()-3000));pausedAt=0;mp.start();}catch(Exception e){error="Playback start failed — tap Play to retry";}update();}else if(mp==null&&!uris.isEmpty())startTrack(track);else update();}
 void pause(){wantPlay=false;if(mp!=null&&prepared){try{if(mp.isPlaying())mp.pause();}catch(Exception e){}pausedAt=System.currentTimeMillis();savePos();}update();}
 void next(){if(track<uris.size()-1){pendingPos=0;startTrack(track+1);}}
 void prev(){if(prepared&&position()>10000){seekToSafe(0);update();}else if(track>0){pendingPos=0;startTrack(track-1);}}
 void seekToSafe(int ms){int p=Math.max(0,ms);if(mp!=null&&prepared){try{int d=duration();if(d>0)p=Math.min(p,Math.max(0,d-500));mp.seekTo(p);}catch(Exception e){pendingPos=p;}}else pendingPos=p;}
 void seekRel(int d){if(prepared)seekToSafe(position()+d);else pendingPos=Math.max(0,pendingPos+d);update();}
 void savePos(){try{getSharedPreferences("bookswitch",0).edit().putInt("play_pos_"+id,position()).putInt("play_track_"+id,track).apply();}catch(Exception e){}}
 public boolean isPlaying(){try{return mp!=null&&mp.isPlaying();}catch(Exception e){return false;}}
 public int position(){try{return mp==null||!prepared?pendingPos:mp.getCurrentPosition();}catch(Exception e){return pendingPos;}}
 public int duration(){try{return mp==null||!prepared?0:Math.max(0,mp.getDuration());}catch(Exception e){return 0;}}
 public String chapterName(){return names.isEmpty()?"":(track+1)+"/"+names.size()+"  "+names.get(Math.min(track,names.size()-1));}
 PendingIntent act(String a,int code){Intent i=new Intent(this,PlaybackService.class);i.setAction(a);
  return PendingIntent.getService(this,code,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 void update(){boolean playing=isPlaying();
  MediaMetadata.Builder mb=new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,title)
   .putString(MediaMetadata.METADATA_KEY_ARTIST,author).putString(MediaMetadata.METADATA_KEY_ALBUM,title)
   .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,chapterName()).putLong(MediaMetadata.METADATA_KEY_DURATION,duration())
   .putLong(MediaMetadata.METADATA_KEY_TRACK_NUMBER,track+1).putLong(MediaMetadata.METADATA_KEY_NUM_TRACKS,Math.max(1,uris.size()));
  if(art!=null)mb.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART,art);
  session.setMetadata(mb.build());
  session.setPlaybackState(new PlaybackState.Builder().setState(buffering?PlaybackState.STATE_BUFFERING:playing?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,position(),playing?speed:0)
   .setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_FAST_FORWARD|PlaybackState.ACTION_REWIND).build());
  Intent open=new Intent(this,MainActivity.class);open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
  PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder nb=new Notification.Builder(this,"playback").setSmallIcon(R.drawable.logo)
   .setContentTitle(title).setContentText(buffering?"Buffering stream…":error!=null&&!error.isEmpty()?error:author+"  •  "+chapterName()).setContentIntent(pi).setVisibility(Notification.VISIBILITY_PUBLIC)
   .addAction(new Notification.Action.Builder(null,"⏮",act("prev",1)).build())
   .addAction(new Notification.Action.Builder(null,"⏪"+getSharedPreferences("bookswitch",0).getInt("skip_back",15),act("rewind",2)).build())
   .addAction(new Notification.Action.Builder(null,playing?"⏸":"▶",act("toggle",3)).build())
   .addAction(new Notification.Action.Builder(null,getSharedPreferences("bookswitch",0).getInt("skip_fwd",30)+"⏩",act("forward",5)).build())
   .addAction(new Notification.Action.Builder(null,"⏭",act("next",4)).build())
   .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,2,3));
  if(art!=null)nb.setLargeIcon(art);
  try{startForeground(42,nb.build());}catch(Exception e){}}
 // Android Auto / Bluetooth / watch browsing
 public BrowserRoot onGetRoot(String pkg,int uid,Bundle hints){return new BrowserRoot("root",null);}
 public void onLoadChildren(String parent,Result<List<MediaBrowser.MediaItem>> result){
  List<MediaBrowser.MediaItem> out=new ArrayList<>();
  if(!title.isEmpty()){MediaDescription d=new MediaDescription.Builder().setMediaId("now").setTitle(title).setSubtitle(author+" • "+chapterName()).build();
   out.add(new MediaBrowser.MediaItem(d,MediaBrowser.MediaItem.FLAG_PLAYABLE));}
  result.sendResult(out);}
 public void onDestroy(){savePos();if(mp!=null)mp.release();if(session!=null)session.release();instance=null;super.onDestroy();}
}
