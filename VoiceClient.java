package ir.legiongames.voice;

import android.content.Context;
import android.media.AudioManager;
import org.json.JSONObject;
import org.json.JSONException;
import okhttp3.*;
import org.webrtc.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class VoiceClient {
 public interface Listener { void onConnected(); void onDisconnected(String why); void onPeerCount(int n); void onError(String message); }
 private final Context context; private final Listener listener; private OkHttpClient http; private WebSocket socket; private PeerConnectionFactory factory; private AudioSource audioSource; private AudioTrack audioTrack; private final Map<String,PeerConnection> peers=new ConcurrentHashMap<>(); private final Map<String,List<IceCandidate>> pendingIce=new ConcurrentHashMap<>(); private final Set<String> makingOffer=Collections.newSetFromMap(new ConcurrentHashMap<>()); private String room,token,ownId; private boolean closed=false,muted=false,deafened=false,joined=false; private AudioManager audio;
 private final List<PeerConnection.IceServer> iceServers=Arrays.asList(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer());
 VoiceClient(Context c,Listener l){context=c.getApplicationContext();listener=l;}
 public void connect(String url,String jwt,String roomName){this.token=jwt;this.room=roomName;closed=false;audio=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);audio.setMode(AudioManager.MODE_IN_COMMUNICATION);audio.setSpeakerphoneOn(true);
  PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions());
  PeerConnectionFactory.Options options=new PeerConnectionFactory.Options();factory=PeerConnectionFactory.builder().setOptions(options).createPeerConnectionFactory();
  audioSource=factory.createAudioSource(new MediaConstraints());audioTrack=factory.createAudioTrack("legion-audio",audioSource);audioTrack.setEnabled(!muted);
  http=new OkHttpClient.Builder().pingInterval(20,java.util.concurrent.TimeUnit.SECONDS).build();Request req=new Request.Builder().url(url).header("Authorization","Bearer "+jwt).build();socket=http.newWebSocket(req,new WebSocketListener(){
   @Override public void onOpen(WebSocket ws,Response response){try{JSONObject a=new JSONObject();a.put("type","auth");a.put("token",token);ws.send(a.toString());}catch(Exception e){fail(e.getMessage());}}
   @Override public void onMessage(WebSocket ws,String text){handle(text);}
   @Override public void onFailure(WebSocket ws,Throwable t,Response r){fail("خطای ارتباط: "+(t.getMessage()==null?"WebSocket":t.getMessage()));}
   @Override public void onClosed(WebSocket ws,int code,String reason){if(!closed)listener.onDisconnected(reason.isEmpty()?"ارتباط بسته شد":reason);cleanup();}
  });
 }
 private void handle(String raw){try{JSONObject m=new JSONObject(raw);String type=m.optString("type");switch(type){
  case "auth-ok": ownId=m.optString("id"); send(obj("type","join","room",room)); break;
  case "auth-error": case "error": fail(m.optString("message","خطای سرور")); break;
  case "joined": joined=true;listener.onConnected();break;
  case "peer-joined": {String id=m.optString("id");if(!id.isEmpty()&&!peers.containsKey(id)){boolean initiator=ownId!=null&&ownId.compareTo(id)<0;createPeer(id,initiator);}count();break;}
  case "peer-left": {String id=m.optString("id");PeerConnection p=peers.remove(id);if(p!=null)p.close();pendingIce.remove(id);count();break;}
  case "offer": case "answer": {String from=m.optString("from");JSONObject d=m.optJSONObject("data");if(d!=null)onDescription(from,d);break;}
  case "ice-candidate": {String from=m.optString("from");JSONObject d=m.optJSONObject("data");if(d!=null)onRemoteIce(from,d);break;}
  case "mute": case "deafen": case "ptt": break;
  default: break;
 }}catch(Exception e){listener.onError("پیام نامعتبر سرور");}}
 private void onDescription(String id, JSONObject data) throws Exception {
    PeerConnection currentPc = peers.get(id);

    if (currentPc == null) {
        currentPc = createPeer(id, false);
    }

    String type = data.optString("type");
    String sdp = data.optString("sdp");

    if (currentPc == null || sdp.isEmpty()) return;

    final PeerConnection pc = currentPc;
    final SessionDescription.Type t =
            type.equals("offer")
                    ? SessionDescription.Type.OFFER
                    : SessionDescription.Type.ANSWER;

    pc.setRemoteDescription(new SdpObserver() {
        public void onCreateSuccess(SessionDescription s) {}

        public void onSetSuccess() {
            flushIce(id);
            if (t == SessionDescription.Type.OFFER) {
                createAnswer(id, pc);
            }
        }

        public void onCreateFailure(String e) {
            fail(e);
        }

        public void onSetFailure(String e) {
            fail(e);
        }
    }, new SessionDescription(t, sdp));
}
 private void createAnswer(String id,PeerConnection pc){pc.createAnswer(new SdpObserver(){public void onCreateSuccess(SessionDescription s){pc.setLocalDescription(simpleObserver(),s);try{JSONObject d=new JSONObject();d.put("type",s.type.canonicalForm());d.put("sdp",s.description);send(obj("type","answer","to",id,"data",d));}catch(Exception e){fail(e.getMessage());}}public void onSetSuccess(){}public void onCreateFailure(String e){fail(e);}public void onSetFailure(String e){fail(e);}},new MediaConstraints());}
 private PeerConnection createPeer(String id,boolean offer){PeerConnection pc=peers.get(id);if(pc!=null)return pc;PeerConnection.RTCConfiguration cfg=new PeerConnection.RTCConfiguration(iceServers);cfg.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;cfg.bundlePolicy=PeerConnection.BundlePolicy.MAXBUNDLE;
  pc=factory.createPeerConnection(cfg,new PeerConnection.Observer(){public void onSignalingChange(PeerConnection.SignalingState s){}public void onIceConnectionChange(PeerConnection.IceConnectionState s){if(s==PeerConnection.IceConnectionState.FAILED||s==PeerConnection.IceConnectionState.DISCONNECTED){} }public void onIceConnectionReceivingChange(boolean b){}public void onIceGatheringChange(PeerConnection.IceGatheringState s){}public void onIceCandidate(IceCandidate c){try{JSONObject d=new JSONObject();d.put("sdpMid",c.sdpMid);d.put("sdpMLineIndex",c.sdpMLineIndex);d.put("candidate",c.sdp);send(obj("type","ice-candidate","to",id,"data",d));}catch(Exception e){fail(e.getMessage());}}public void onIceCandidatesRemoved(IceCandidate[] c){}public void onAddStream(MediaStream s){}public void onRemoveStream(MediaStream s){}public void onDataChannel(DataChannel d){}public void onRenegotiationNeeded(){}public void onAddTrack(RtpReceiver r,MediaStream[] s){}public void onTrack(RtpTransceiver t){if(t.getReceiver()!=null&&t.getReceiver().track() instanceof AudioTrack){AudioTrack a=(AudioTrack)t.getReceiver().track();a.setEnabled(!deafened);}}});
  if(pc==null)return null;pc.addTrack(audioTrack,Collections.singletonList("legion-room"));peers.put(id,pc);if(offer)createOffer(id,pc);return pc;
 }
 private void createOffer(String id,PeerConnection pc){makingOffer.add(id);pc.createOffer(new SdpObserver(){public void onCreateSuccess(SessionDescription s){pc.setLocalDescription(simpleObserver(),s);try{JSONObject d=new JSONObject();d.put("type",s.type.canonicalForm());d.put("sdp",s.description);send(obj("type","offer","to",id,"data",d));}catch(Exception e){fail(e.getMessage());}finally{makingOffer.remove(id);}}public void onSetSuccess(){}public void onCreateFailure(String e){makingOffer.remove(id);fail(e);}public void onSetFailure(String e){makingOffer.remove(id);fail(e);}},new MediaConstraints());}
 private SdpObserver simpleObserver(){return new SdpObserver(){public void onCreateSuccess(SessionDescription s){}public void onSetSuccess(){}public void onCreateFailure(String e){fail(e);}public void onSetFailure(String e){fail(e);}};}
 private void onRemoteIce(String id,JSONObject d)throws Exception{String candidate=d.optString("candidate");if(candidate.isEmpty())return;IceCandidate c=new IceCandidate(d.optString("sdpMid"),d.optInt("sdpMLineIndex"),candidate);PeerConnection pc=peers.get(id);if(pc==null||pc.getRemoteDescription()==null){pendingIce.computeIfAbsent(id,k->new ArrayList<>()).add(c);}else pc.addIceCandidate(c);}
 private void flushIce(String id){PeerConnection pc=peers.get(id);List<IceCandidate> list=pendingIce.remove(id);if(pc!=null&&list!=null)for(IceCandidate c:list)pc.addIceCandidate(c);}
 private JSONObject obj(Object... kv)throws JSONException{JSONObject o=new JSONObject();for(int i=0;i<kv.length;i+=2)o.put(String.valueOf(kv[i]),kv[i+1]);return o;}
 private void send(JSONObject o){WebSocket w=socket;if(w!=null)w.send(o.toString());}
 public void setMuted(boolean v){muted=v;if(audioTrack!=null)audioTrack.setEnabled(!v);sendQuiet("mute",v);}
 public void setDeafened(boolean v){deafened=v;for(PeerConnection pc:peers.values())for(RtpTransceiver t:pc.getTransceivers())if(t.getReceiver()!=null&&t.getReceiver().track() instanceof AudioTrack)((AudioTrack)t.getReceiver().track()).setEnabled(!v);sendQuiet("deafen",v);}
 public void setPtt(boolean v){if(audioTrack!=null)audioTrack.setEnabled(v||!muted);sendQuiet("ptt",v);}
 private void sendQuiet(String type,boolean v){try{send(obj("type",type,"value",v));}catch(Exception ignored){}}
 private void count(){listener.onPeerCount(peers.size()+1);}
 private void fail(String s){listener.onError(s==null?"خطای نامشخص":s);disconnect();}
 public void disconnect(){closed=true;try{send(new JSONObject().put("type","leave"));}catch(Exception ignored){}if(socket!=null)socket.close(1000,"client leave");cleanup();listener.onDisconnected("خروج از اتاق");}
 public void close(){closed=true;cleanup();}
 private void cleanup(){for(PeerConnection p:peers.values())try{p.close();}catch(Exception ignored){}peers.clear();pendingIce.clear();if(audioTrack!=null){audioTrack.dispose();audioTrack=null;}if(audioSource!=null){audioSource.dispose();audioSource=null;}if(factory!=null){factory.dispose();factory=null;}if(audio!=null){audio.setSpeakerphoneOn(false);audio.setMode(AudioManager.MODE_NORMAL);}if(http!=null){http.dispatcher().executorService().shutdown();http=null;}socket=null;joined=false;ownId=null;}
}
