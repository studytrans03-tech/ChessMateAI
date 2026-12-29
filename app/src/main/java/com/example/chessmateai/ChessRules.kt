package com.example.chessmateai

/**
 * Local chess move validator for the board editor.
 * Uses standard chess movement, check detection, castling and en-passant.
 */
object ChessRules {
    fun isLegalMove(
        board: Array<CharArray>,
        fr: Int, fc: Int, tr: Int, tc: Int,
        whiteToMove: Boolean,
        castling: String,
        enPassant: String
    ): Boolean {
        if (fr !in 0..7 || tr !in 0..7 || fc !in 0..7 || tc !in 0..7) return false
        val piece = board[fr][fc]
        if (piece == ' ' || piece.isUpperCase() != whiteToMove) return false
        val target = board[tr][tc]
        if (target != ' ' && target.isUpperCase() == whiteToMove) return false
        if (target.lowercaseChar() == 'k') return false

        val dr = tr - fr
        val dc = tc - fc
        val clear = when {
            dr == 0 && dc != 0 -> pathClear(board, fr, fc, tr, tc)
            dc == 0 && dr != 0 -> pathClear(board, fr, fc, tr, tc)
            kotlin.math.abs(dr) == kotlin.math.abs(dc) && dr != 0 -> pathClear(board, fr, fc, tr, tc)
            else -> true
        }
        val pseudo = when (piece.lowercaseChar()) {
            'p' -> pawnMove(board, fr, fc, tr, tc, whiteToMove, enPassant)
            'n' -> (kotlin.math.abs(dr) == 2 && kotlin.math.abs(dc) == 1) ||
                  (kotlin.math.abs(dr) == 1 && kotlin.math.abs(dc) == 2)
            'b' -> kotlin.math.abs(dr) == kotlin.math.abs(dc) && dr != 0 && clear
            'r' -> ((dr == 0 && dc != 0) || (dc == 0 && dr != 0)) && clear
            'q' -> ((dr == 0 && dc != 0) || (dc == 0 && dr != 0) ||
                    (kotlin.math.abs(dr) == kotlin.math.abs(dc) && dr != 0)) && clear
            'k' -> (kotlin.math.abs(dr) <= 1 && kotlin.math.abs(dc) <= 1 && (dr != 0 || dc != 0)) ||
                   canCastle(board, fr, fc, tr, tc, whiteToMove, castling)
            else -> false
        }
        if (!pseudo) return false

        val copy = Array(8) { board[it].clone() }
        copy[tr][tc] = piece
        copy[fr][fc] = ' '
        if (piece.lowercaseChar() == 'p' && enPassant != "-" &&
            square(tr, tc) == enPassant && fc != tc && target == ' ') {
            copy[if (whiteToMove) tr + 1 else tr - 1][tc] = ' '
        }
        if (piece.lowercaseChar() == 'k' && kotlin.math.abs(tc - fc) == 2) {
            if (tc == 6) { copy[tr][5] = copy[tr][7]; copy[tr][7] = ' ' }
            else { copy[tr][3] = copy[tr][0]; copy[tr][0] = ' ' }
        }
        return !isKingAttacked(copy, whiteToMove)
    }

    private fun pawnMove(b: Array<CharArray>, fr: Int, fc: Int, tr: Int, tc: Int,
                         white: Boolean, ep: String): Boolean {
        val dir = if (white) -1 else 1
        val start = if (white) 6 else 1
        val dr = tr - fr
        val dc = tc - fc
        if (dc == 0 && b[tr][tc] == ' ') {
            if (dr == dir) return true
            if (fr == start && dr == 2 * dir && b[fr + dir][fc] == ' ') return true
        }
        if (kotlin.math.abs(dc) == 1 && dr == dir) {
            if (b[tr][tc] != ' ' && b[tr][tc].isUpperCase() != white) return true
            if (ep != "-" && square(tr, tc) == ep) return true
        }
        return false
    }

    private fun canCastle(b: Array<CharArray>, fr: Int, fc: Int, tr: Int, tc: Int,
                          white: Boolean, rights: String): Boolean {
        val row = if (white) 7 else 0
        if (fr != row || fc != 4 || tr != row || (tc != 2 && tc != 6)) return false
        val right = if (white) if (tc == 6) 'K' else 'Q' else if (tc == 6) 'k' else 'q'
        if (!rights.contains(right)) return false
        val rook = if (white) 'R' else 'r'
        val rookCol = if (tc == 6) 7 else 0
        if (b[row][rookCol] != rook) return false
        val between = if (tc == 6) listOf(5, 6) else listOf(1, 2, 3)
        if (between.any { b[row][it] != ' ' }) return false
        if (isSquareAttacked(b, row, 4, !white)) return false
        val transit = if (tc == 6) 5 else 3
        if (isSquareAttacked(b, row, transit, !white) || isSquareAttacked(b, row, tc, !white)) return false
        return true
    }

    private fun pathClear(b: Array<CharArray>, fr: Int, fc: Int, tr: Int, tc: Int): Boolean {
        val sr = (tr - fr).compareTo(0)
        val sc = (tc - fc).compareTo(0)
        var r = fr + sr
        var c = fc + sc
        while (r != tr || c != tc) {
            if (b[r][c] != ' ') return false
            r += sr; c += sc
        }
        return true
    }

    private fun isKingAttacked(b: Array<CharArray>, white: Boolean): Boolean {
        val king = if (white) 'K' else 'k'
        for (r in 0..7) for (c in 0..7) if (b[r][c] == king) {
            return isSquareAttacked(b, r, c, !white)
        }
        return true
    }

    private fun isSquareAttacked(b: Array<CharArray>, r: Int, c: Int, byWhite: Boolean): Boolean {
        for (fr in 0..7) for (fc in 0..7) {
            val p = b[fr][fc]
            if (p == ' ' || p.isUpperCase() != byWhite) continue
            val dr = r - fr
            val dc = c - fc
            val attacks = when (p.lowercaseChar()) {
                'p' -> dr == (if (byWhite) -1 else 1) && kotlin.math.abs(dc) == 1
                'n' -> (kotlin.math.abs(dr) == 2 && kotlin.math.abs(dc) == 1) ||
                       (kotlin.math.abs(dr) == 1 && kotlin.math.abs(dc) == 2)
                'k' -> kotlin.math.abs(dr) <= 1 && kotlin.math.abs(dc) <= 1 && (dr != 0 || dc != 0)
                'b' -> kotlin.math.abs(dr) == kotlin.math.abs(dc) && dr != 0 && pathClear(b, fr, fc, r, c)
                'r' -> ((dr == 0 && dc != 0) || (dc == 0 && dr != 0)) && pathClear(b, fr, fc, r, c)
                'q' -> ((dr == 0 && dc != 0) || (dc == 0 && dr != 0) ||
                        (kotlin.math.abs(dr) == kotlin.math.abs(dc) && dr != 0)) && pathClear(b, fr, fc, r, c)
                else -> false
            }
            if (attacks) return true
        }
        return false
    }

    private fun square(r: Int, c: Int) = "${'a' + c}${8 - r}"
}
