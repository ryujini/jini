package com.ryujini.jinijanggi.engine

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** 엔진이 MultiPV 로 내놓은 후보 수 하나. [rank] 는 1부터(1 = 최선). */
data class EngineLine(val move: String, val rank: Int, val scoreCp: Int?)

/**
 * 엔진이 본 한 판의 형세(수를 둘 차례인 쪽 기준).
 * [scoreCp] 는 센티폰(100 = 졸 하나), [mateIn] 은 외통수까지 남은 수(음수 = 둘 차례인 쪽이 지는 자리).
 */
data class EngineEval(val scoreCp: Int?, val mateIn: Int?)

/**
 * Fairy-Stockfish (janggi 변형) 와 UCI 로 이야기하는 아주 작은 클라이언트.
 *
 * APK 안에는 엔진이 `lib/libjanggi.so` 라는 이름의 실행 파일로 들어갑니다.
 * (안드로이드는 lib*.so 만 설치 때 풀어 주기 때문에 이름만 라이브러리입니다.)
 */
class UciEngine(private val binary: File, private val workDir: File? = null) {

    private var process: Process? = null
    private var stdin: BufferedWriter? = null
    private var stdout: BufferedReader? = null
    private var reader: Thread? = null
    private val lines = LinkedBlockingQueue<String>()

    @Volatile
    var engineName: String = ""
        private set

    val isRunning: Boolean
        get() {
            val p = process ?: return false
            return try {
                p.isAlive
            } catch (e: Exception) {
                false
            }
        }

    /** 엔진을 띄우고 UCI 핸드셰이크까지 마칩니다. 실패하면 false. */
    fun start(timeoutMs: Long = 20000): Boolean {
        if (!binary.isFile) return false
        return try {
            val pb = if (workDir != null) ProcessBuilder(binary.absolutePath).directory(workDir)
            else ProcessBuilder(binary.absolutePath)
            pb.redirectErrorStream(true)
            val p = pb.start()
            process = p
            stdin = BufferedWriter(OutputStreamWriter(p.outputStream, Charsets.UTF_8))
            stdout = BufferedReader(InputStreamReader(p.inputStream, Charsets.UTF_8))
            val t = Thread {
                try {
                    while (true) {
                        val line = stdout?.readLine() ?: break
                        lines.offer(line)
                    }
                } catch (e: Exception) {
                    // 엔진이 끝나면 조용히 멈춥니다.
                }
            }
            t.isDaemon = true
            t.start()
            reader = t

            send("uci")
            val idLine = waitFor({ it.startsWith("id name") }, timeoutMs)
            engineName = idLine?.removePrefix("id name")?.trim() ?: "Fairy-Stockfish"
            if (waitFor({ it == "uciok" }, timeoutMs) == null) {
                close()
                return false
            }
            setOption("UCI_Variant", "janggi")
            setOption("Threads", "1")
            setOption("Hash", "32")
            isReady(timeoutMs)
        } catch (e: Exception) {
            close()
            false
        }
    }

    fun setOption(name: String, value: String) {
        send("setoption name $name value $value")
    }

    fun isReady(timeoutMs: Long = 10000): Boolean {
        send("isready")
        return waitFor({ it == "readyok" }, timeoutMs) != null
    }

    fun newGame() {
        send("ucinewgame")
        isReady(5000)
    }

    /** 한 수를 둡니다. bestmove 문자열(예: a1a3, 제자리 e2e2) 또는 null. */
    fun bestMove(
        fen: String,
        movetimeMs: Int,
        skill: Int? = null,
        limitStrength: Boolean? = null,
        elo: Int? = null,
        extraMoves: String? = null
    ): String? {
        val lines = search(fen, skill, multiPv = 1, nodes = null, movetimeMs = movetimeMs, limitStrength = limitStrength, elo = elo)
        return lines.firstOrNull()?.move
    }

    /**
     * 지금 판을 얼마나 유리하게 보는지 한 번 평가합니다(AI 기권 판단에 씁니다).
     * 난이도 설정과 상관없이 **최고 기력**(Skill 20, 제한 없음)으로 짧게 탐색합니다.
     */
    fun evaluate(fen: String, movetimeMs: Int = 500): EngineEval? {
        runCatching {
            setOption("Skill Level", "20")
            setOption("UCI_LimitStrength", "false")
            setOption("MultiPV", "1")
        }
        val moves = if (fen.isBlank()) "" else " fen $fen"
        lastPosition = "position$moves"
        send(lastPosition)
        send("go movetime $movetimeMs")

        var cp: Int? = null
        var mate: Int? = null
        val deadline = System.currentTimeMillis() + movetimeMs + 8000L
        while (true) {
            val left = deadline - System.currentTimeMillis()
            if (left <= 0) break
            val line = try {
                lines.poll(minOf(left, 300L), TimeUnit.MILLISECONDS)
            } catch (e: InterruptedException) {
                break
            } ?: continue
            if (line.startsWith("bestmove")) break
            if (!line.startsWith("info")) continue
            val parts = line.split(" ").filter { it.isNotBlank() }
            val mpvIdx = parts.indexOf("multipv")
            if (mpvIdx >= 0 && (parts.getOrNull(mpvIdx + 1)?.toIntOrNull() ?: 1) > 1) continue
            val scoreIdx = parts.indexOf("score")
            if (scoreIdx < 0) continue
            when (parts.getOrNull(scoreIdx + 1)) {
                "cp" -> {
                    cp = parts.getOrNull(scoreIdx + 2)?.toIntOrNull()
                    mate = null
                }

                "mate" -> {
                    mate = parts.getOrNull(scoreIdx + 2)?.toIntOrNull()
                    cp = null
                }
            }
        }
        if (cp == null && mate == null) return null
        return EngineEval(cp, mate)
    }

    /**
     * MultiPV 로 여러 후보 수를 받아 옵니다(난이도별 확률 선택에 씁니다).
     *
     * [nodes] 가 있으면 `go nodes N`, 없으면 `go movetime M` 으로 탐색합니다.
     * 결과는 순위(1위부터) 순서입니다. 엔진이 bestmove 만 주고 info 를 주지 않으면
     * bestmove 하나만 담아 돌려줍니다.
     */
    fun search(
        fen: String,
        skill: Int? = null,
        multiPv: Int = 1,
        nodes: Int? = null,
        movetimeMs: Int? = null,
        limitStrength: Boolean? = null,
        elo: Int? = null
    ): List<EngineLine> {
        if (skill != null) setOption("Skill Level", skill.coerceIn(0, 20).toString())
        setOption("MultiPV", multiPv.coerceAtLeast(1).toString())
        if (limitStrength != null) setOption("UCI_LimitStrength", if (limitStrength) "true" else "false")
        if (elo != null) setOption("UCI_Elo", elo.toString())

        val moves = if (fen.isBlank()) "" else " fen $fen"
        lastPosition = "position$moves"
        send(lastPosition)
        if (nodes != null) send("go nodes $nodes") else send("go movetime ${movetimeMs ?: 500}")

        val timeout = if (nodes != null) (5000L + nodes / 20L).coerceIn(6000L, 90000L)
        else ((movetimeMs ?: 500) + 25000L)

        val found = LinkedHashMap<Int, EngineLine>()
        var best = "0000"
        val deadline = System.currentTimeMillis() + timeout
        while (true) {
            val left = deadline - System.currentTimeMillis()
            if (left <= 0) break
            val line = try {
                lines.poll(minOf(left, 500L), TimeUnit.MILLISECONDS)
            } catch (e: InterruptedException) {
                break
            } ?: continue
            if (line.startsWith("bestmove")) {
                val parts = line.split(" ").filter { it.isNotBlank() }
                if (parts.size >= 2) best = parts[1]
                break
            }
            if (!line.startsWith("info")) continue
            val parts = line.split(" ").filter { it.isNotBlank() }
            val rank = parts.indexOf("multipv").takeIf { it >= 0 }?.let { parts.getOrNull(it + 1)?.toIntOrNull() } ?: 1
            val scoreIdx = parts.indexOf("score")
            val scoreCp = if (scoreIdx >= 0 && parts.getOrNull(scoreIdx + 1) == "cp") {
                parts.getOrNull(scoreIdx + 2)?.toIntOrNull()
            } else null
            val pvIdx = parts.indexOf("pv")
            if (pvIdx >= 0) {
                val mv = parts.getOrNull(pvIdx + 1) ?: continue
                if (mv == "(none)") continue
                found[rank] = EngineLine(mv, rank, scoreCp)
            }
        }

        val out = found.values.sortedBy { it.rank }.toMutableList()
        if (best != "0000" && out.none { it.move == best }) {
            out.add(0, EngineLine(best, 1, null))
        }
        return out
    }

    /* 마지막으로 보낸 position 을 스스로 기억합니다. go 는 그 판을 둡니다. */
    private var lastPosition = "position startpos"

    fun move(fen: String, movetimeMs: Int) {
        val moves = if (fen.isBlank()) "" else " fen $fen"
        lastPosition = "position$moves"
        send(lastPosition)
        send("go movetime $movetimeMs")
    }

    /** 같은 판에서 탐색을 다시 시킵니다. */
    fun goAgain(movetimeMs: Int) {
        send("go movetime $movetimeMs")
    }

    /**
     * perft — 엔진이 본 자세의 합법수를 세어 돌려줍니다(키: UCI 수, 값: 그 수의 노드 수).
     *
     * 장기판은 9×10 이라 파일이 i, 줄이 10 까지 있습니다. 그래서 두 칸이 모두 10번째 줄이면
     * `g10f10` 처럼 **여섯 자** 수가 나옵니다(v1.0.12 전에는 네다섯 자만 받아 그런 수를 놓쳤습니다).
     */
    fun perft(fen: String, depth: Int): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        send("position fen $fen")
        send("go perft $depth")
        val deadline = System.currentTimeMillis() + 120000
        var nodes = -1L
        while (System.currentTimeMillis() < deadline) {
            val line = lines.poll(500, TimeUnit.MILLISECONDS) ?: continue
            if (line.startsWith("Nodes searched")) {
                nodes = line.substringAfter(":").trim().toLongOrNull() ?: -1L
                break
            }
            val idx = line.lastIndexOf(": ")
            if (idx > 0) {
                val mv = line.substring(0, idx).trim()
                val cnt = line.substring(idx + 2).trim().toLongOrNull()
                if (cnt != null && mv.length in 4..6) out[mv] = cnt
            }
        }
        if (nodes >= 0) out["_nodes"] = nodes
        return out
    }

    /** 엔진에 지금 바로 멈추라고 합니다. */
    fun interrupt() {
        try {
            send("stop")
        } catch (e: Exception) {
            // 무시
        }
    }

    fun stop() {
        try {
            send("stop")
            waitFor({ it.startsWith("bestmove") }, 4000)
        } catch (e: Exception) {
            // 무시
        }
    }

    fun close() {
        try {
            send("quit")
        } catch (e: Exception) {
            // 무시
        }
        try {
            stdin?.close()
        } catch (e: Exception) {
            // 무시
        }
        try {
            process?.destroy()
        } catch (e: Exception) {
            // 무시
        }
        reader?.interrupt()
        process = null
        stdin = null
        stdout = null
        reader = null
        lines.clear()
    }

    private fun send(cmd: String) {
        val w = stdin ?: throw IOException("engine is not running")
        w.write(cmd)
        w.write("\n")
        w.flush()
    }

    private fun waitFor(predicate: (String) -> Boolean, timeoutMs: Long): String? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            val left = deadline - System.currentTimeMillis()
            if (left <= 0) return null
            val line = try {
                lines.poll(minOf(left, 500), TimeUnit.MILLISECONDS)
            } catch (e: InterruptedException) {
                return null
            } ?: continue
            if (predicate(line)) return line
        }
    }
}
