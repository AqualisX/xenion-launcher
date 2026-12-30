package com.xenoorigin.xenion.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule

/**
 * [Calls] over WebRTC: encrypted, straight from phone to phone, with no server between them. A public STUN
 * server tells each phone the address others see it at. The mic is only recorded while a call sends it.
 */
class WebRtcCalls(context: Context) : Calls {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var module: JavaAudioDeviceModule? = null
    private var factory: PeerConnectionFactory? = null
    private var source: AudioSource? = null
    private var voice: AudioTrack? = null

    private fun factory(): PeerConnectionFactory = factory ?: run {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(app).createInitializationOptions())
        // sounds like the game does (loudspeaker or headphones, the media volume), not like a phone call at your ear;
        // WebRTC itself takes your friends' voices out of what the mic hears
        val m = JavaAudioDeviceModule.builder(app).setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            .setUseHardwareAcousticEchoCanceler(false).setUseHardwareNoiseSuppressor(false)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .createAudioDeviceModule()
        module = m
        val f = PeerConnectionFactory.builder().setAudioDeviceModule(m).createPeerConnectionFactory()
        source = f.createAudioSource(MediaConstraints()); voice = f.createAudioTrack("voice", source)
        f.also { factory = it }
    }

    override fun start(offer: String?, ready: (String) -> Unit, state: (Boolean) -> Unit): Calls.Link = Line(offer, ready, state).also { it.open() }

    override fun end() {
        runCatching { voice?.dispose(); source?.dispose(); factory?.dispose(); module?.release() }
        voice = null; source = null; factory = null; module = null
    }

    private inner class Line(private val offer: String?, private val ready: (String) -> Unit, private val state: (Boolean) -> Unit) : Calls.Link, PeerConnection.Observer {
        private var pc: PeerConnection? = null
        private var dead = false; private var told = false
        private var open = false; private var hear = true
        @Volatile private var level = 0.0
        override val loud: Boolean get() { ask(); return level > 0.02 }

        /** On the main thread, unless this call is over. */
        private fun ui(what: () -> Unit) { main.post { if (!dead) runCatching(what).onFailure { broke() } } }
        private fun broke() { if (!dead) state(false) }

        fun open() = ui {
            if (offer != null && !CallNote.audioOnly(offer)) return@ui broke()
            val config = PeerConnection.RTCConfiguration(listOf(PeerConnection.IceServer.builder(STUN).createIceServer())).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.DISABLED
            }
            val p = factory().createPeerConnection(config, this) ?: return@ui broke()
            pc = p
            if (offer == null) {
                p.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO, RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_RECV))
                p.createOffer(Then { mine(it) }, MediaConstraints())
            } else p.setRemoteDescription(Then {
                p.transceivers.forEach { it.direction = RtpTransceiver.RtpTransceiverDirection.SEND_RECV }
                p.createAnswer(Then { mine(it) }, MediaConstraints())
            }, SessionDescription(SessionDescription.Type.OFFER, offer))
            apply()
        }
        private fun mine(d: SessionDescription?) {
            pc?.setLocalDescription(Then { main.postDelayed({ tell() }, GATHER_MS) }, d ?: return broke())
        }
        /** Everything goes over in one note, once this phone's addresses are known (or after a short wait). */
        private fun tell() {
            if (dead || told) return
            val d = pc?.localDescription ?: return
            told = true; ready(d.description); apply()
        }
        private fun apply() {
            val p = pc ?: return
            for (t in p.transceivers) {
                val want = if (open) voice else null
                if (t.sender.track()?.id() != want?.id()) t.sender.setTrack(want, false)
                t.receiver.track()?.setEnabled(hear)
            }
        }
        private fun ask() {
            pc?.takeIf { !dead }?.getStats { r ->
                level = r.statsMap.values.firstOrNull { it.type == "inbound-rtp" }?.members?.get("audioLevel") as? Double ?: 0.0
            }
        }

        override fun answered(sdp: String) = ui {
            if (!CallNote.audioOnly(sdp)) return@ui broke()
            if (pc?.signalingState() == PeerConnection.SignalingState.HAVE_LOCAL_OFFER) pc?.setRemoteDescription(Then { apply() }, SessionDescription(SessionDescription.Type.ANSWER, sdp))
        }
        override fun mic(on: Boolean) { open = on; runCatching { apply() } }
        override fun heard(on: Boolean) { hear = on; runCatching { apply() } }
        override fun close() { dead = true; val p = pc; pc = null; runCatching { p?.dispose() } }

        override fun onConnectionChange(s: PeerConnection.PeerConnectionState) = ui {
            if (s == PeerConnection.PeerConnectionState.CONNECTED) { apply(); state(true) } else if (s == PeerConnection.PeerConnectionState.FAILED) broke()
        }
        override fun onIceGatheringChange(s: PeerConnection.IceGatheringState) { if (s == PeerConnection.IceGatheringState.COMPLETE) ui { tell() } }
        override fun onSignalingChange(s: PeerConnection.SignalingState?) {}
        override fun onIceConnectionChange(s: PeerConnection.IceConnectionState?) {}
        override fun onIceConnectionReceivingChange(on: Boolean) {}
        override fun onIceCandidate(c: IceCandidate?) {}
        override fun onIceCandidatesRemoved(c: Array<out IceCandidate>?) {}
        override fun onAddStream(s: MediaStream?) {}
        override fun onRemoveStream(s: MediaStream?) {}
        override fun onDataChannel(d: DataChannel?) {}
        override fun onRenegotiationNeeded() {}

        /** The next step once this one worked; the try ends when it didn't. */
        private inner class Then(private val next: (SessionDescription?) -> Unit) : SdpObserver {
            override fun onCreateSuccess(d: SessionDescription?) = ui { next(d) }
            override fun onSetSuccess() = ui { next(null) }
            override fun onCreateFailure(why: String?) = ui { broke() }
            override fun onSetFailure(why: String?) = ui { broke() }
        }
    }

    private companion object {
        const val STUN = "stun:stun.cloudflare.com:3478"
        const val GATHER_MS = 2_500L
    }
}
