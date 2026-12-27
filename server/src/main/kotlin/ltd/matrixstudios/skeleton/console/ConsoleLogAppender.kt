package ltd.matrixstudios.skeleton.console

import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.UnsynchronizedAppenderBase
import ch.qos.logback.core.encoder.Encoder

class ConsoleLogAppender : UnsynchronizedAppenderBase<ILoggingEvent>()
{
    var encoder: Encoder<ILoggingEvent>? = null

    override fun start()
    {
        if (encoder == null)
        {
            addError("The appender $name needs an encoder")
            return
        }

        super.start()
    }

    override fun append(event: ILoggingEvent)
    {
        val bytes = encoder?.encode(event) ?: return

        SkeletonConsole.printAbove(String(bytes, Charsets.UTF_8).trimEnd('\n', '\r'))
    }
}
