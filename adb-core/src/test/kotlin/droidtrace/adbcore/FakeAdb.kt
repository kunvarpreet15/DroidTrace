package droidtrace.adbcore

import kotlin.system.exitProcess

/** Standalone JVM child so tests exercise real process pipes on every CI operating system. */
object FakeAdb {
    @JvmStatic
    fun main(args: Array<String>) {
        if (args.toList() == listOf("devices", "-l")) {
            print("List of devices attached\r\n")
            print("emulator-5554  device product:sdk model:Pixel_10 device:emu transport_id:1\r\n")
            print("serial2\toffline\nserial3 unauthorized\nserial4 recovery\n\n")
            return
        }
        check(args.take(5) == listOf("-s", "emulator-5554", "shell", "-T", "-n"))
        when (val remote = args[5]) {
            "'lines'" -> {
                print("one\r\n\ntwo")
            }

            "'follow'" -> {
                println(ProcessHandle.current().pid())
                System.out.flush()
                Thread.sleep(30000)
            }

            "'fail'" -> {
                System.err.print("x".repeat(200000) + "disconnected")
                exitProcess(7)
            }

            else -> {
                if (remote.contains("'missing'")) {
                    System.err.print("device offline")
                    exitProcess(1)
                }
                if (remote.contains("'truncated'")) return
                System.err.print("e".repeat(200000))
                print(remote + "\n\n17")
            }
        }
    }
}
