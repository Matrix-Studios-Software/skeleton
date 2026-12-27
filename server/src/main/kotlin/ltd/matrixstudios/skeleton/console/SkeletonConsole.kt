package ltd.matrixstudios.skeleton.console

import ltd.matrixstudios.skeleton.configuration.SkeletonConfigurationService
import ltd.matrixstudios.skeleton.console.commands.ConsoleCommands
import org.jline.reader.EndOfFileException
import org.jline.reader.LineReader
import org.jline.reader.LineReaderBuilder
import org.jline.reader.UserInterruptException
import org.jline.terminal.Terminal
import org.jline.terminal.TerminalBuilder
import org.jline.utils.AttributedString
import org.jline.utils.AttributedStyle
import org.jline.utils.InfoCmp
import org.slf4j.LoggerFactory
import java.io.File
import kotlin.concurrent.thread

object SkeletonConsole : ConsoleOutput
{
    private const val PROMPT = "skeleton> "
    private const val HISTORY_FILE = ".skeleton-history"

    private val logger = LoggerFactory.getLogger("skeleton.console")

    @Volatile
    private var terminal: Terminal? = null

    @Volatile
    private var reader: LineReader? = null

    fun start()
    {
        thread(name = "Skeleton - Console", isDaemon = true) {
            try
            {
                run()
            } catch (exception: Exception)
            {
                logger.error("The console stopped unexpectedly", exception)
            }
        }
    }

    override fun line(text: String) = write(text)

    override fun error(text: String) = write(styled(text, AttributedStyle.DEFAULT.foreground(AttributedStyle.RED)))

    override fun printAbove(text: String)
    {
        val current = reader

        if (current == null)
        {
            write(text)
        } else
        {
            current.printAbove(text)
        }
    }

    override fun prompt(text: String): String? = try
    {
        reader?.readLine(text)
    } catch (interrupt: UserInterruptException)
    {
        null
    } catch (end: EndOfFileException)
    {
        null
    }

    override fun clear()
    {
        terminal?.let {
            it.puts(InfoCmp.Capability.clear_screen)
            it.flush()
        }
    }

    private fun run()
    {
        val registry = ConsoleCommands.registry()
        val console = TerminalBuilder.builder().system(true).dumb(true).build()
        val lineReader = LineReaderBuilder.builder()
            .terminal(console)
            .appName("skeleton")
            .completer(ConsoleCompleter(registry))
            .variable(LineReader.HISTORY_FILE, File(SkeletonConfigurationService.configFolder(), HISTORY_FILE).toPath())
            .build()

        val interactive = console.type != Terminal.TYPE_DUMB && console.type != Terminal.TYPE_DUMB_COLOR

        terminal = console
        reader = lineReader

        line("Skeleton console is ready. Type help to see every command.")

        while (true)
        {
            try
            {
                lineReader.readLine(PROMPT)
            } catch (interrupt: UserInterruptException)
            {
                continue
            } catch (end: EndOfFileException)
            {
                if (interactive)
                {
                    line("Type stop to shut down Skeleton.")
                    continue
                }

                break
            }

            val words = lineReader.parsedLine.words().filter { it.isNotBlank() }

            if (words.isNotEmpty())
            {
                registry.dispatch(words, this)
            }
        }

        reader = null
        line("[Skeleton] [Console] The console input closed. Skeleton keeps running.")
    }

    private fun write(text: String)
    {
        val console = terminal

        if (console == null)
        {
            println(text)
            return
        }

        console.writer().println(text)
        console.flush()
    }

    private fun styled(text: String, style: AttributedStyle): String =
        terminal?.let { AttributedString(text, style).toAnsi(it) } ?: text
}
