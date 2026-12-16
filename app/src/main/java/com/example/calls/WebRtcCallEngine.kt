package com.example.calls

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RendererCommon
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import kotlin.coroutines.resume

enum class WebRtcConnectionStage {
    IDLE,
    INITIALIZING,
    GATHERING,
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    FAILED,
}

class WebRtcCallEngine(
    private val appContext: Context,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onStageChanged: (WebRtcConnectionStage, String) -> Unit,
) {
    private var eglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnection: PeerConnection? = null

    private var audioSource: AudioSource? = null
    private var localAudioTrackImpl: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrackImpl: VideoTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var isRemoteDescriptionSet = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private var isReleased = false

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    val eglContext: EglBase.Context?
        get() = eglBase?.eglBaseContext

    @Synchronized
    fun initialize(isVideo: Boolean): Result<Unit> = runCatching {
        if (isReleased) error("WebRTC engine already released")
        if (peerConnection != null) return@runCatching

        onStageChanged(WebRtcConnectionStage.INITIALIZING, "Starting WebRTC audio/video engine...")

        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(appContext)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
        )

        val egl = EglBase.create()
        eglBase = egl

        val adm = JavaAudioDeviceModule.builder(appContext)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        audioDeviceModule = adm

        val encoderFactory = DefaultVideoEncoderFactory(egl.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(egl.eglBaseContext)

        val factory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
        peerConnectionFactory = factory

        configureAudioFocus(isVideo)

        val rtcConfig = PeerConnection.RTCConfiguration(buildIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = factory.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    when (newState) {
                        PeerConnection.IceConnectionState.CHECKING ->
                            onStageChanged(WebRtcConnectionStage.CONNECTING, "Checking ICE peer path...")
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED ->
                            onStageChanged(WebRtcConnectionStage.CONNECTED, "DTLS-SRTP Connected")
                        PeerConnection.IceConnectionState.DISCONNECTED ->
                            onStageChanged(WebRtcConnectionStage.DISCONNECTED, "Connection interrupted...")
                        PeerConnection.IceConnectionState.FAILED ->
                            onStageChanged(WebRtcConnectionStage.FAILED, "ICE peer connection failed (check network/TURN)")
                        PeerConnection.IceConnectionState.CLOSED ->
                            onStageChanged(WebRtcConnectionStage.DISCONNECTED, "Connection closed")
                        else -> Unit
                    }
                }

                override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                    when (newState) {
                        PeerConnection.PeerConnectionState.CONNECTING ->
                            onStageChanged(WebRtcConnectionStage.CONNECTING, "Negotiating DTLS-SRTP...")
                        PeerConnection.PeerConnectionState.CONNECTED ->
                            onStageChanged(WebRtcConnectionStage.CONNECTED, "DTLS-SRTP Connected")
                        PeerConnection.PeerConnectionState.FAILED ->
                            onStageChanged(WebRtcConnectionStage.FAILED, "WebRTC connection failed")
                        PeerConnection.PeerConnectionState.DISCONNECTED ->
                            onStageChanged(WebRtcConnectionStage.DISCONNECTED, "Peer disconnected")
                        else -> Unit
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit

                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {
                    if (newState == PeerConnection.IceGatheringState.GATHERING) {
                        onStageChanged(WebRtcConnectionStage.GATHERING, "Gathering ICE candidates...")
                    }
                }

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null && !isReleased) {
                        onLocalIceCandidate(candidate)
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit

                override fun onAddStream(stream: MediaStream?) {
                    val remoteVideo = stream?.videoTracks?.firstOrNull()
                    if (remoteVideo != null) {
                        _remoteVideoTrack.value = remoteVideo
                    }
                }

                override fun onRemoveStream(stream: MediaStream?) {
                    _remoteVideoTrack.value = null
                }

                override fun onDataChannel(channel: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }
            }
        ) ?: error("Unable to create WebRTC PeerConnection")

        peerConnection = pc

        val aSource = factory.createAudioSource(MediaConstraints())
        audioSource = aSource
        val aTrack = factory.createAudioTrack("AM_AUDIO_TRACK", aSource).apply {
            setEnabled(true)
        }
        localAudioTrackImpl = aTrack
        pc.addTrack(aTrack, listOf("AM_STUDIO_STREAM"))

        if (isVideo) {
            setupLocalCameraTrack(factory, egl, pc)
        }
    }

    private fun setupLocalCameraTrack(
        factory: PeerConnectionFactory,
        egl: EglBase,
        pc: PeerConnection,
    ) {
        val enumerator = if (Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            Camera1Enumerator(false)
        }
        val cameraNames = enumerator.deviceNames
        val chosenCamera = cameraNames.firstOrNull { enumerator.isFrontFacing(it) }
            ?: cameraNames.firstOrNull()
            ?: return

        val capturer = enumerator.createCapturer(chosenCamera, null) ?: return
        videoCapturer = capturer

        val helper = SurfaceTextureHelper.create("AMCaptureThread", egl.eglBaseContext)
        surfaceTextureHelper = helper

        val vSource = factory.createVideoSource(capturer.isScreencast)
        videoSource = vSource
        capturer.initialize(helper, appContext, vSource.capturerObserver)
        runCatching {
            capturer.startCapture(720, 1280, 30)
        }.onFailure {
            runCatching { capturer.startCapture(640, 480, 24) }
        }

        val vTrack = factory.createVideoTrack("AM_VIDEO_TRACK", vSource).apply {
            setEnabled(true)
        }
        localVideoTrackImpl = vTrack
        _localVideoTrack.value = vTrack
        pc.addTrack(vTrack, listOf("AM_STUDIO_STREAM"))
    }

    suspend fun createOfferSdp(isVideo: Boolean): Result<String> = runCatching {
        val pc = peerConnection ?: error("PeerConnection not initialized")
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
        }
        val offer = suspendCancellableCoroutine<SessionDescription> { cont ->
            pc.createOffer(object : SdpObserver {
                override fun onCreateSuccess(desc: SessionDescription?) {
                    if (desc != null && cont.isActive) cont.resume(desc)
                }

                override fun onCreateFailure(error: String?) {
                    if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException(error ?: "createOffer failed")))
                }

                override fun onSetSuccess() = Unit
                override fun onSetFailure(error: String?) = Unit
            }, constraints)
        }
        setLocalDescription(pc, offer)
        offer.description
    }

    suspend fun acceptOfferAndCreateAnswerSdp(offerSdp: String, isVideo: Boolean): Result<String> = runCatching {
        val pc = peerConnection ?: error("PeerConnection not initialized")
        setRemoteDescription(pc, SessionDescription(SessionDescription.Type.OFFER, offerSdp))

        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
        }
        val answer = suspendCancellableCoroutine<SessionDescription> { cont ->
            pc.createAnswer(object : SdpObserver {
                override fun onCreateSuccess(desc: SessionDescription?) {
                    if (desc != null && cont.isActive) cont.resume(desc)
                }

                override fun onCreateFailure(error: String?) {
                    if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException(error ?: "createAnswer failed")))
                }

                override fun onSetSuccess() = Unit
                override fun onSetFailure(error: String?) = Unit
            }, constraints)
        }
        setLocalDescription(pc, answer)
        answer.description
    }

    suspend fun applyRemoteAnswerSdp(answerSdp: String): Result<Unit> = runCatching {
        val pc = peerConnection ?: error("PeerConnection not initialized")
        if (isRemoteDescriptionSet) return@runCatching
        setRemoteDescription(pc, SessionDescription(SessionDescription.Type.ANSWER, answerSdp))
    }

    @Synchronized
    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, sdp: String) {
        if (isReleased) return
        val candidate = IceCandidate(sdpMid, sdpMLineIndex, sdp)
        val pc = peerConnection
        if (pc != null && isRemoteDescriptionSet) {
            pc.addIceCandidate(candidate)
        } else {
            pendingRemoteCandidates.add(candidate)
        }
    }

    fun setMicMuted(muted: Boolean) {
        localAudioTrackImpl?.setEnabled(!muted)
    }

    fun setCameraEnabled(enabled: Boolean) {
        localVideoTrackImpl?.setEnabled(enabled)
    }

    fun switchCamera() {
        (videoCapturer as? CameraVideoCapturer)?.switchCamera(null)
    }

    fun setSpeakerEnabled(enabled: Boolean) {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val targetType = if (enabled) AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            val device = am.availableCommunicationDevices.firstOrNull { it.type == targetType }
            if (device != null) {
                am.setCommunicationDevice(device)
            }
        } else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = enabled
        }
    }

    private fun configureAudioFocus(speakerDefault: Boolean) {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        setSpeakerEnabled(speakerDefault)
    }

    private suspend fun setLocalDescription(pc: PeerConnection, sdp: SessionDescription) {
        suspendCancellableCoroutine<Unit> { cont ->
            pc.setLocalDescription(object : SdpObserver {
                override fun onSetSuccess() {
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onSetFailure(error: String?) {
                    if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException(error ?: "setLocalDescription failed")))
                }

                override fun onCreateSuccess(p0: SessionDescription?) = Unit
                override fun onCreateFailure(p0: String?) = Unit
            }, sdp)
        }
    }

    private suspend fun setRemoteDescription(pc: PeerConnection, sdp: SessionDescription) {
        suspendCancellableCoroutine<Unit> { cont ->
            pc.setRemoteDescription(object : SdpObserver {
                override fun onSetSuccess() {
                    synchronized(this@WebRtcCallEngine) {
                        isRemoteDescriptionSet = true
                        pendingRemoteCandidates.forEach { pc.addIceCandidate(it) }
                        pendingRemoteCandidates.clear()
                    }
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onSetFailure(error: String?) {
                    if (cont.isActive) cont.resumeWith(Result.failure(IllegalStateException(error ?: "setRemoteDescription failed")))
                }

                override fun onCreateSuccess(p0: SessionDescription?) = Unit
                override fun onCreateFailure(p0: String?) = Unit
            }, sdp)
        }
    }

    private fun buildIceServers(): List<PeerConnection.IceServer> {
        val servers = mutableListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        )
        val turnUrl = BuildConfig.WEBRTC_TURN_URL.trim()
        val isRealTurnUrl = turnUrl.isNotBlank() &&
            !turnUrl.startsWith("YOUR_", ignoreCase = true) &&
            (turnUrl.startsWith("turn:", ignoreCase = true) || turnUrl.startsWith("turns:", ignoreCase = true))
        if (isRealTurnUrl) {
            val builder = PeerConnection.IceServer.builder(turnUrl)
            val turnUser = BuildConfig.WEBRTC_TURN_USERNAME.trim()
            if (turnUser.isNotBlank() && !turnUser.startsWith("YOUR_", ignoreCase = true)) {
                builder.setUsername(turnUser)
            }
            val turnCred = BuildConfig.WEBRTC_TURN_CREDENTIAL.trim()
            if (turnCred.isNotBlank() && !turnCred.startsWith("YOUR_", ignoreCase = true)) {
                builder.setPassword(turnCred)
            }
            servers.add(builder.createIceServer())
        }
        return servers
    }

    @Synchronized
    fun release() {
        if (isReleased) return
        isReleased = true
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        pendingRemoteCandidates.clear()

        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null

        runCatching { localVideoTrackImpl?.dispose() }
        localVideoTrackImpl = null
        runCatching { videoSource?.dispose() }
        videoSource = null

        runCatching { localAudioTrackImpl?.dispose() }
        localAudioTrackImpl = null
        runCatching { audioSource?.dispose() }
        audioSource = null

        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null

        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null

        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null

        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null

        runCatching { eglBase?.release() }
        eglBase = null

        runCatching {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am?.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am?.isSpeakerphoneOn = false
            }
            am?.mode = AudioManager.MODE_NORMAL
        }
    }
}

@Composable
fun WebRtcVideoSurface(
    videoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    mirror: Boolean,
    modifier: Modifier = Modifier,
) {
    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(rendererRef, videoTrack) {
        val renderer = rendererRef
        val track = videoTrack
        if (renderer != null && track != null) {
            runCatching { track.addSink(renderer) }
        }
        onDispose {
            if (renderer != null && track != null) {
                runCatching { track.removeSink(renderer) }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { rendererRef?.release() }
            rendererRef = null
        }
    }

    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                if (eglContext != null) {
                    runCatching { init(eglContext, null) }
                }
                setMirror(mirror)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                rendererRef = this
            }
        },
        update = { view ->
            view.setMirror(mirror)
        },
        modifier = modifier.background(ObsidianBlack),
    )
}
