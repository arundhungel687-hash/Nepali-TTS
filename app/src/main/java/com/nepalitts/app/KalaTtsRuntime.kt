package com.nepalitts.app
import android.content.Context
import java.io.File

/** Lazily loads the verified Kala checkpoint and pinned Nepali frontend. */
internal object KalaTtsRuntime {
 private val lock = Any()
 private val inferenceLock = Any()
 @Volatile private var runner: KalaOrtRunner? = null
 @Volatile private var lexicon: Map<String, List<String>>? = null
 @Volatile private var vocabulary: KalaTokenEncoder.Vocabulary? = null
 fun initialize(context: Context) = synchronized(lock) {
  if (runner != null && lexicon != null && vocabulary != null) return@synchronized
  check(KalaModelInstaller.isInstalled(context)) { "Kala को नेपाली आवाज पूर्ण रूपमा स्थापना भएको छैन" }
  val directory = KalaModelInstaller.modelDirectory(context)
  val configText = File(directory, KalaModelInstaller.CONFIG_FILE).readText(Charsets.UTF_8)
  check(KalaModelInstaller.validateConfigText(configText)) { "Kala को config.json प्रमाणीकरण असफल भयो" }
  val loadedVocabulary = KalaTokenEncoder.vocabularyFromConfig(configText)
  val loadedLexicon = KalaLexicon.load(File(directory, KalaModelInstaller.LEXICON_FILE))
  val loadedRunner = KalaOrtRunner(File(directory, KalaModelInstaller.MODEL_FILE).absolutePath)
  vocabulary = loadedVocabulary
  lexicon = loadedLexicon
  runner = loadedRunner
 }

 /** Stream bounded float-PCM chunks and stop between inference/chunk boundaries. */
 /** Run one tiny real Kala inference off the UI thread so the first user sentence
  * does not pay the ONNX graph's cold-kernel initialization cost. The sample is
  * discarded; only the user's requested text is ever sent to Android TTS output.
  */
 fun prewarm(context: Context, speakerId: Long) = synchronized(inferenceLock) {
  require(speakerId in 0L..5L) { "Kala speaker ID is outside the checkpoint" }
  initialize(context)
  val activeRunner = runner ?: error("Kala ONNX runtime तयार भएन")
  val activeLexicon = lexicon ?: error("Kala शब्दकोश तयार भएन")
  val activeVocabulary = vocabulary ?: error("Kala token तालिका तयार भएन")
  val encoded = KalaG2pPipeline.encode("अ", activeLexicon, activeVocabulary)
  val samples = activeRunner.synthesize(encoded.tokenIds.toLongArray(), speakerId)
  check(samples.isNotEmpty()) { "Kala पहिलो inference ले अडियो उत्पादन गरेन" }
 }

 fun synthesize(context: Context, text: String, speakerId: Long,
  isCancelled: () -> Boolean, onSamples: (FloatArray) -> Boolean): Long =
  synchronized(inferenceLock) {
   initialize(context)
   val activeRunner = runner ?: error("Kala ONNX runtime तयार भएन")
   val activeLexicon = lexicon ?: error("Kala शब्दकोश तयार भएन")
   val activeVocabulary = vocabulary ?: error("Kala token तालिका तयार भएन")
   val sentences = text.split(Regex("(?<=[।!?])\\s+|[\\r\\n]+"))
    .map { it.trim() }.filter { it.isNotEmpty() }
   check(sentences.isNotEmpty()) { "नेपाली पाठ खाली छ" }
   var total = 0L
   for ((sentenceIndex, sentence) in sentences.withIndex()) {
    if (isCancelled()) break
    val encoded = KalaG2pPipeline.encode(sentence, activeLexicon, activeVocabulary)
    // Very short edge fades remove abrupt waveform joins without changing the
    // model's phonemes. A brief pause makes sentence boundaries easier to hear.
    val samples = KalaAudioSmoother.fadeEdges(activeRunner.synthesize(encoded.tokenIds.toLongArray(), speakerId))
    var offset = 0
    while (offset < samples.size && !isCancelled()) {
     val end = minOf(offset + 8192, samples.size)
     if (!onSamples(samples.copyOfRange(offset, end))) return@synchronized total
     total += (end - offset).toLong()
     offset = end
    }
    if (sentenceIndex < sentences.lastIndex && !isCancelled()) {
     val pause = KalaAudioSmoother.sentencePause()
     var pauseOffset = 0
     while (pauseOffset < pause.size && !isCancelled()) {
      val end = minOf(pauseOffset + 8192, pause.size)
      if (!onSamples(pause.copyOfRange(pauseOffset, end))) return@synchronized total
      total += (end - pauseOffset).toLong()
      pauseOffset = end
     }
    }
   }
   total
  }

 fun release() = synchronized(inferenceLock) {
  synchronized(lock) {
   runCatching { runner?.close() }
   runner = null; lexicon = null; vocabulary = null;
  }
 }
}
