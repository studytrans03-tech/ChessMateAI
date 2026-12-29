package com.example.chessmateai

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.widget.FrameLayout
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import fr.axl_lvy.stockfish_multiplatform.getStockfish
import fr.axl_lvy.stockfish_multiplatform.Score
import kotlinx.coroutines.runBlocking

class MainActivity : Activity() {
    private val captureRequestCode = 1001
    private val notificationRequestCode = 1002
    private val board = Array(8) { CharArray(8) }
    private val squares = Array(8) { arrayOfNulls<Button>(8) }
    private var selected: Pair<Int, Int>? = null
    private var bestMoveFrom: Pair<Int, Int>? = null
    private var bestMoveTo: Pair<Int, Int>? = null
    private var whiteToMove = true
    private var castlingRights = "KQkq"
    private var enPassantTarget = "-"
    private var halfmoveClock = 0
    private var fullmoveNumber = 1
    private val castlingSnapshots = mutableListOf<String>()
    private val enPassantSnapshots = mutableListOf<String>()
    private val halfmoveSnapshots = mutableListOf<Int>()
    private val fullmoveSnapshots = mutableListOf<Int>()
    private val moveHistory = mutableListOf<String>()
    private val boardSnapshots = mutableListOf<Array<CharArray>>()
    private val turnSnapshots = mutableListOf<Boolean>()
    private lateinit var status: TextView
    private lateinit var fenInput: EditText
    private lateinit var fenOutput: TextView
    private lateinit var boardGrid: GridLayout
    private lateinit var arrowOverlay: MoveArrowView
    private lateinit var analysisOutput: TextView
    private lateinit var analyzeButton: Button
    private lateinit var mateButton: Button
    private lateinit var historyOutput: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStartingPosition()
        buildScreen()
        renderBoard()
        refreshFen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 12, 14, 18)
            setBackgroundColor(Color.rgb(247, 247, 243))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val heading = TextView(this).apply {
            text = "♟ ChessMate AI"
            textSize = 27f
            setTextColor(Color.rgb(25, 45, 40))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 4)
        }
        status = TextView(this).apply {
            text = "Offline board editor • Analysis & practice"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
            setPadding(0, 0, 0, 12)
        }
        boardGrid = GridLayout(this).apply {
            rowCount = 8
            columnCount = 8
            useDefaultMargins = false
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        val boardSize = (resources.displayMetrics.widthPixels - 36).coerceAtMost(720)
        val boardFrame = FrameLayout(this)
        boardFrame.addView(boardGrid, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        arrowOverlay = MoveArrowView(this)
        boardFrame.addView(arrowOverlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val boardWrap = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(boardFrame, LinearLayout.LayoutParams(boardSize, boardSize))
        }
        for (r in 0..7) for (c in 0..7) {
            val cell = Button(this).apply {
                textSize = 25f
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                setPadding(0, 0, 0, 0)
                isAllCaps = false
                setOnClickListener { onSquareTap(r, c) }
            }
            squares[r][c] = cell
            boardGrid.addView(cell, GridLayout.LayoutParams(
                GridLayout.spec(r, 1f), GridLayout.spec(c, 1f)).apply {
                width = 0
                height = 0
            })
        }
        val turnRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        val turnButton = Button(this).apply {
            text = "Side to move: White"
            setOnClickListener {
                whiteToMove = !whiteToMove
                text = if (whiteToMove) "Side to move: White" else "Side to move: Black"
                refreshFen()
            }
        }
        turnRow.addView(turnButton, LinearLayout.LayoutParams(0, -2, 1f))
        val reset = Button(this).apply {
            text = "New game"
            setOnClickListener {
                setStartingPosition()
                selected = null
                bestMoveFrom = null
                bestMoveTo = null
                arrowOverlay.clearMove()
                moveHistory.clear()
                boardSnapshots.clear()
                turnSnapshots.clear()
                castlingRights = "KQkq"
                enPassantTarget = "-"
                halfmoveClock = 0
                fullmoveNumber = 1
                castlingSnapshots.clear()
                enPassantSnapshots.clear()
                halfmoveSnapshots.clear()
                fullmoveSnapshots.clear()
                historyOutput.text = "No moves yet."
                whiteToMove = true
                turnButton.text = "Side to move: White"
                renderBoard()
                refreshFen()
                status.text = "Starting chess position loaded."
            }
        }
        turnRow.addView(reset)
        fenInput = EditText(this).apply {
            textSize = 12f
            minLines = 2
            hint = "Paste FEN position here"
            setTextColor(Color.BLACK)
        }
        val loadFen = Button(this).apply {
            text = "Load FEN"
            setOnClickListener {
                val ok = loadFen(fenInput.text.toString().trim())
                status.text = if (ok) "FEN loaded. Tap a piece, then its destination to edit the position." else "Invalid FEN. Please check the 8 rows and piece letters."
            }
        }
        fenOutput = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.rgb(40, 55, 50))
            setPadding(4, 8, 4, 8)
        }
        val copyFen = Button(this).apply {
            text = "Copy current FEN"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Chess FEN", currentFen()))
                status.text = "FEN copied to clipboard."
            }
        }
        historyOutput = TextView(this).apply {
            text = "No moves yet."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(6, 8, 6, 8)
        }
        val undoButton = Button(this).apply {
            text = "Undo last move"
            setOnClickListener { undoLastMove() }
        }
        analysisOutput = TextView(this).apply {
            text = "Stockfish analysis will appear here."
            textSize = 14f
            setTextColor(Color.rgb(25, 45, 40))
            setPadding(6, 10, 6, 10)
        }
        analyzeButton = Button(this).apply {
            text = "Analyze position with Stockfish"
            setOnClickListener { analyzeCurrentPosition(12) }
        }
        mateButton = Button(this).apply {
            text = "Search for quick mate"
            setOnClickListener { analyzeCurrentPosition(18) }
        }
        val captureRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val startCapture = Button(this).apply {
            text = "Start screen capture"
            setOnClickListener { requestNotificationPermissionThenCapture() }
        }
        val stopCapture = Button(this).apply {
            text = "Stop capture"
            setOnClickListener {
                stopService(Intent(this@MainActivity, ScreenCaptureService::class.java))
                status.text = "Screen capture stopped."
            }
        }
        captureRow.addView(startCapture, LinearLayout.LayoutParams(0, -2, 1f))
        captureRow.addView(stopCapture, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(heading)
        content.addView(status)
        content.addView(boardWrap)
        content.addView(turnRow)
        content.addView(TextView(this).apply {
            text = "Position (FEN)"
            textSize = 16f
            setTextColor(Color.BLACK)
            setPadding(4, 12, 4, 0)
        })
        content.addView(fenOutput)
        content.addView(copyFen)
        content.addView(analyzeButton)
        content.addView(mateButton)
        content.addView(analysisOutput)
        content.addView(undoButton)
        content.addView(TextView(this).apply { text = "Move history"; textSize = 16f; setTextColor(Color.BLACK) })
        content.addView(historyOutput)
        content.addView(fenInput)
        content.addView(loadFen)
        content.addView(TextView(this).apply {
            text = "Board editor: tap a piece, then its destination square. Captures and undo are supported. Legal chess rules are not yet enforced."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(4, 12, 4, 8)
        })
        content.addView(captureRow)
        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
        turnButton.tag = "turn"
    }

    private inner class MoveArrowView(context: Context) : View(context) {
        private var fromSquare: Pair<Int, Int>? = null
        private var toSquare: Pair<Int, Int>? = null
        private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 95, 220)
            alpha = 205
            style = Paint.Style.STROKE
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
        }
        private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 95, 220)
            alpha = 205
            style = Paint.Style.FILL
        }

        fun setMove(from: Pair<Int, Int>, to: Pair<Int, Int>) {
            fromSquare = from
            toSquare = to
            invalidate()
        }

        fun clearMove() {
            fromSquare = null
            toSquare = null
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val from = fromSquare ?: return
            val to = toSquare ?: return
            val cellW = width / 8f
            val cellH = height / 8f
            val sx = (from.second + 0.5f) * cellW
            val sy = (from.first + 0.5f) * cellH
            val ex = (to.second + 0.5f) * cellW
            val ey = (to.first + 0.5f) * cellH
            canvas.drawLine(sx, sy, ex, ey, arrowPaint)
            val angle = kotlin.math.atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            val head = 22f
            val leftX = ex - head * kotlin.math.cos(angle - Math.PI / 6).toFloat()
            val leftY = ey - head * kotlin.math.sin(angle - Math.PI / 6).toFloat()
            val rightX = ex - head * kotlin.math.cos(angle + Math.PI / 6).toFloat()
            val rightY = ey - head * kotlin.math.sin(angle + Math.PI / 6).toFloat()
            val path = Path().apply {
                moveTo(ex, ey)
                lineTo(leftX, leftY)
                lineTo(rightX, rightY)
                close()
            }
            canvas.drawPath(path, headPaint)
        }
    }

    private fun setStartingPosition() {
        val rows = arrayOf("rnbqkbnr", "pppppppp", "........", "........", "........", "........", "PPPPPPPP", "RNBQKBNR")
        for (r in 0..7) for (c in 0..7) board[r][c] = if (rows[r][c] == '.') ' ' else rows[r][c]
    }


    private fun onSquareTap(r: Int, c: Int) {
        val piece = board[r][c]
        val prev = selected
        if (prev == null) {
            if (piece != ' ') {
                selected = r to c
                status.text = "Selected ${pieceName(piece)} at ${squareName(r, c)}. Choose destination."
            } else status.text = "Select a piece first."
            renderBoard()
            return
        }
        if (prev.first == r && prev.second == c) {
            selected = null
            status.text = "Selection cleared."
            renderBoard()
            return
        }
        val movingPiece = board[prev.first][prev.second]
        if (piece != ' ' && piece.isUpperCase() == movingPiece.isUpperCase()) {
            selected = r to c
            status.text = "Selected ${pieceName(piece)} at ${squareName(r, c)}."
            renderBoard()
            return
        }
        val toName = squareName(r, c)
        if (!ChessRules.isLegalMove(board, prev.first, prev.second, r, c,
                whiteToMove, castlingRights, enPassantTarget)) {
            status.text = "Illegal move. Check piece movement, king safety, and whose turn it is."
            selected = null
            renderBoard()
            return
        }
        var capturedPiece = board[r][c]
        val isEnPassant = movingPiece.lowercaseChar() == 'p' &&
            prev.second != c && capturedPiece == ' ' && enPassantTarget == toName
        if (isEnPassant) capturedPiece = board[if (whiteToMove) r + 1 else r - 1][c]
        castlingSnapshots.add(castlingRights)
        enPassantSnapshots.add(enPassantTarget)
        halfmoveSnapshots.add(halfmoveClock)
        fullmoveSnapshots.add(fullmoveNumber)
        boardSnapshots.add(Array(8) { row -> board[row].clone() })
        turnSnapshots.add(whiteToMove)
        val fromName = squareName(prev.first, prev.second)
        moveHistory.add("$fromName-$toName")
        updateCastlingRights(movingPiece, fromName, capturedPiece, toName)
        enPassantTarget = "-"
        if (movingPiece.lowercaseChar() == 'p' && kotlin.math.abs(r - prev.first) == 2) {
            enPassantTarget = squareName((r + prev.first) / 2, c)
        }
        halfmoveClock = if (movingPiece.lowercaseChar() == 'p' || capturedPiece != ' ') 0 else halfmoveClock + 1
        if (!whiteToMove) fullmoveNumber++
        board[r][c] = movingPiece
        board[prev.first][prev.second] = ' '
        if (isEnPassant) board[if (whiteToMove) r + 1 else r - 1][c] = ' '
        if (movingPiece.lowercaseChar() == 'k' && kotlin.math.abs(c - prev.second) == 2) {
            if (c == 6) {
                board[r][5] = board[r][7]
                board[r][7] = ' '
            } else {
                board[r][3] = board[r][0]
                board[r][0] = ' '
            }
        }
        if (movingPiece == 'P' && r == 0) board[r][c] = 'Q'
        if (movingPiece == 'p' && r == 7) board[r][c] = 'q'
        selected = null
        bestMoveFrom = null
        bestMoveTo = null
        arrowOverlay.clearMove()
        whiteToMove = !whiteToMove
        status.text = "Position updated. (Manual editor; legal move rules are not enforced.)"
        renderBoard()
        refreshFen()
        historyOutput.text = moveHistory.mapIndexed { index, move ->
            "${index + 1}. $move"
        }.joinToString("\n").ifEmpty { "No moves yet." }
        findButtonByTextPrefix("Side to move:")?.text =
            if (whiteToMove) "Side to move: White" else "Side to move: Black"
    }

    private fun undoLastMove() {
        if (boardSnapshots.isEmpty()) {
            status.text = "There is no move to undo."
            return
        }
        val previous = boardSnapshots.removeAt(boardSnapshots.lastIndex)
        for (r in 0..7) for (c in 0..7) board[r][c] = previous[r][c]
        whiteToMove = turnSnapshots.removeAt(turnSnapshots.lastIndex)
        castlingRights = castlingSnapshots.removeAt(castlingSnapshots.lastIndex)
        enPassantTarget = enPassantSnapshots.removeAt(enPassantSnapshots.lastIndex)
        halfmoveClock = halfmoveSnapshots.removeAt(halfmoveSnapshots.lastIndex)
        fullmoveNumber = fullmoveSnapshots.removeAt(fullmoveSnapshots.lastIndex)
        moveHistory.removeAt(moveHistory.lastIndex)
        selected = null
        bestMoveFrom = null
        bestMoveTo = null
        arrowOverlay.clearMove()
        renderBoard()
        refreshFen()
        historyOutput.text = moveHistory.mapIndexed { index, move ->
            "${index + 1}. $move"
        }.joinToString("\n").ifEmpty { "No moves yet." }
        findButtonByTextPrefix("Side to move:")?.text =
            if (whiteToMove) "Side to move: White" else "Side to move: Black"
        status.text = "Last manual move undone."
    }

    private fun updateCastlingRights(piece: Char, from: String, captured: Char, to: String) {
        val rights = castlingRights.toCharArray().toMutableSet()
        when (piece) {
            'K' -> { rights.remove('K'); rights.remove('Q') }
            'k' -> { rights.remove('k'); rights.remove('q') }
            'R' -> if (from == "a1") rights.remove('Q') else if (from == "h1") rights.remove('K')
            'r' -> if (from == "a8") rights.remove('q') else if (from == "h8") rights.remove('k')
        }
        if (captured == 'R') {
            if (to == "a1") rights.remove('Q') else if (to == "h1") rights.remove('K')
        } else if (captured == 'r') {
            if (to == "a8") rights.remove('q') else if (to == "h8") rights.remove('k')
        }
        castlingRights = listOf('K', 'Q', 'k', 'q').filter { it in rights }.joinToString("").ifEmpty { "-" }
    }

    private fun findButtonByTextPrefix(prefix: String): Button? {
        fun walk(v: View): Button? {
            if (v is Button && v.text.toString().startsWith(prefix)) return v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))?.let { return it }
            return null
        }
        return walk(window.decorView)
    }

    private fun renderBoard() {
        val light = Color.rgb(238, 238, 210)
        val dark = Color.rgb(118, 150, 86)
        for (r in 0..7) for (c in 0..7) {
            val b = squares[r][c] ?: continue
            b.text = pieceGlyph(board[r][c])
            val base = if ((r + c) % 2 == 0) light else dark
            val chosen = selected?.let { it.first == r && it.second == c } == true
            val fromHint = bestMoveFrom?.let { it.first == r && it.second == c } == true
            val toHint = bestMoveTo?.let { it.first == r && it.second == c } == true
            val tint = when {
                chosen -> Color.rgb(245, 205, 66)
                fromHint -> Color.rgb(105, 170, 235)
                toHint -> Color.rgb(105, 205, 135)
                else -> base
            }
            b.backgroundTintList = ColorStateList.valueOf(tint)
            b.setTextColor(if (board[r][c].isUpperCase()) Color.WHITE else Color.BLACK)
        }
    }

    private fun pieceGlyph(p: Char): String = when (p) {
        'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
        'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
        else -> ""
    }
    private fun pieceName(p: Char) = when (p.lowercaseChar()) {
        'k' -> "King"; 'q' -> "Queen"; 'r' -> "Rook"; 'b' -> "Bishop"; 'n' -> "Knight"; else -> "Pawn"
    }
    private fun squareName(r: Int, c: Int) = "${'a' + c}${8 - r}"

    private fun currentFen(): String {
        val rows = (0..7).joinToString("/") { r ->
            val out = StringBuilder()
            var empty = 0
            for (c in 0..7) {
                val p = board[r][c]
                if (p == ' ') empty++ else {
                    if (empty > 0) { out.append(empty); empty = 0 }
                    out.append(p)
                }
            }
            if (empty > 0) out.append(empty)
            out.toString()
        }
        return "$rows ${if (whiteToMove) "w" else "b"} $castlingRights $enPassantTarget $halfmoveClock $fullmoveNumber"
    }

    private fun refreshFen() { fenOutput.text = currentFen() }

    private fun analyzeCurrentPosition(depth: Int) {
        val whiteKings = board.sumOf { row -> row.count { it == 'K' } }
        val blackKings = board.sumOf { row -> row.count { it == 'k' } }
        if (whiteKings != 1 || blackKings != 1) {
            status.text = "Analysis needs exactly one White King and one Black King."
            return
        }
        val fen = currentFen()
        analyzeButton.isEnabled = false
        mateButton.isEnabled = false
        analysisOutput.text = "Stockfish 18 is analyzing this position..."
        status.text = "Offline analysis running. Please wait."
        Thread {
            val result = runCatching {
                runBlocking {
                    val engine = getStockfish()
                    engine.setPosition(fen = fen)
                    engine.search(depth = depth)
                }
            }
            runOnUiThread {
                analyzeButton.isEnabled = true
                mateButton.isEnabled = true
                result.onSuccess { answer ->
                    val info = answer.info.lastOrNull()
                    val scoreText = when (val score = info?.score) {
                        is Score.Cp -> "Evaluation: " + "%.2f".format(score.centipawns / 100.0)
                        is Score.Mate -> "Forced mate in " + score.moves + " half-moves"
                        else -> "Evaluation unavailable"
                    }
                    val line = info?.pv?.take(8)?.joinToString(" ") ?: answer.bestMove
                    val likelyReply = info?.pv?.getOrNull(1) ?: "Not available"
                    val hasBoardMove = answer.bestMove.length >= 4 &&
                        answer.bestMove[0] in 'a'..'h' && answer.bestMove[2] in 'a'..'h' &&
                        answer.bestMove[1] in '1'..'8' && answer.bestMove[3] in '1'..'8'
                    if (hasBoardMove) {
                        bestMoveFrom = (8 - answer.bestMove[1].digitToInt()) to (answer.bestMove[0] - 'a')
                        bestMoveTo = (8 - answer.bestMove[3].digitToInt()) to (answer.bestMove[2] - 'a')
                        arrowOverlay.setMove(bestMoveFrom!!, bestMoveTo!!)
                        renderBoard()
                    }
                    val arrow = if (hasBoardMove) {
                        answer.bestMove.substring(0, 2) + " → " + answer.bestMove.substring(2, 4)
                    } else answer.bestMove
                    analysisOutput.text = "Best move: " + arrow + "\n" + scoreText +
                        "\nLikely opponent reply: " + likelyReply +
                        "\nLine: " + line + "\nDepth: " + (info?.depth ?: depth)
                    status.text = "Stockfish analysis complete."
                }.onFailure { error ->
                    analysisOutput.text = "Analysis error: " + (error.message ?: "Unknown error")
                    status.text = "Could not analyze this position."
                }
            }
        }.start()
    }

    private fun loadFen(fen: String): Boolean {
        val parts = fen.split(Regex("\\s+"))
        if (parts.size < 2) return false
        val rows = parts[0].split("/")
        if (rows.size != 8 || parts[1] !in listOf("w", "b")) return false
        val temp = Array(8) { CharArray(8) { ' ' } }
        for (r in 0..7) {
            var c = 0
            for (ch in rows[r]) {
                if (ch in '1'..'8') c += ch.digitToInt()
                else if (ch in "KQRBNPkqrbnp" && c < 8) temp[r][c++] = ch
                else return false
                if (c > 8) return false
            }
            if (c != 8) return false
        }
        for (r in 0..7) for (c in 0..7) board[r][c] = temp[r][c]
        whiteToMove = parts[1] == "w"
        castlingRights = if (parts.size >= 3 && parts[2] != "-") parts[2] else "-"
        enPassantTarget = if (parts.size >= 4) parts[3] else "-"
        halfmoveClock = if (parts.size >= 5) parts[4].toIntOrNull() ?: 0 else 0
        fullmoveNumber = if (parts.size >= 6) parts[5].toIntOrNull() ?: 1 else 1
        moveHistory.clear()
        boardSnapshots.clear()
        turnSnapshots.clear()
        castlingSnapshots.clear()
        enPassantSnapshots.clear()
        halfmoveSnapshots.clear()
        fullmoveSnapshots.clear()
        historyOutput.text = "No moves yet."
        selected = null
        bestMoveFrom = null
        bestMoveTo = null
        arrowOverlay.clearMove()
        renderBoard()
        refreshFen()
        findButtonByTextPrefix("Side to move:")?.text = if (whiteToMove) "Side to move: White" else "Side to move: Black"
        return true
    }

    private fun requestNotificationPermissionThenCapture() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), notificationRequestCode)
            return
        }
        launchScreenCapturePermission()
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == notificationRequestCode) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) launchScreenCapturePermission()
            else status.text = "Allow notifications, then tap Start screen capture again."
        }
    }
    private fun launchScreenCapturePermission() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequestCode)
    }
    @Deprecated("Kept for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequestCode && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.RESULT_CODE, resultCode)
                putExtra(ScreenCaptureService.RESULT_DATA, data)
            }
            startForegroundService(service)
            status.text = "Screen capture is running. Board recognition is not connected yet."
        } else if (requestCode == captureRequestCode) status.text = "Screen capture was cancelled."
    }
}
