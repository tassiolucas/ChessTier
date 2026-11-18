package app.chesstier.training.pack

/** Verification recorded when the trap lines were written (generated, do not edit by hand): Stockfish 16.1, depth 18; loss in centipawns against the best move of the mover. */

/** Student moves of the trap lines: key "pack/line/ply" -> centipawns the move loses (negative = noise at this depth). */
val trapStudentLoss: Map<String, Int> = mapOf(
    "italiana/legal/1" to 0,
    "italiana/legal/3" to 8,
    "italiana/legal/5" to 16,
    "italiana/legal/7" to 38,
    "italiana/legal/9" to -27,
    "italiana/legal/11" to -1,
    "italiana/legal/13" to -1,
    "budapeste/mate-em-d3/2" to 0,
    "budapeste/mate-em-d3/4" to 52,
    "budapeste/mate-em-d3/6" to -7,
    "budapeste/mate-em-d3/8" to 7,
    "budapeste/mate-em-d3/10" to -6,
    "budapeste/mate-em-d3/12" to -3,
    "budapeste/mate-em-d3/14" to 2,
    "budapeste/mate-em-d3/16" to -1,
    "gambito-dama-recusado/elefante/2" to 1,
    "gambito-dama-recusado/elefante/4" to 4,
    "gambito-dama-recusado/elefante/6" to -2,
    "gambito-dama-recusado/elefante/8" to 9,
    "gambito-dama-recusado/elefante/10" to -3,
    "gambito-dama-recusado/elefante/12" to 21,
    "gambito-dama-recusado/elefante/14" to 1,
    "gambito-dama-recusado/elefante/16" to 50,
    "gambito-dama-recusado/elefante/18" to -22,
    "vienense/frankenstein-dracula/1" to 7,
    "vienense/frankenstein-dracula/3" to 23,
    "vienense/frankenstein-dracula/5" to 14,
    "vienense/frankenstein-dracula/7" to -4,
    "vienense/frankenstein-dracula/9" to 19,
    "vienense/frankenstein-dracula/11" to -3,
    "vienense/frankenstein-dracula/13" to -5,
    "vienense/frankenstein-dracula/15" to 6,
    "vienense/frankenstein-dracula/17" to -9,
    "vienense/frankenstein-dracula/19" to 7,
)

/** The opponent's decisive error in each trap line: key "pack/line/ply" -> centipawns the move loses. */
val trapOpponentLoss: Map<String, Int> = mapOf(
    "italiana/legal/8" to 198,
    "italiana/legal/10" to 2729,
    "budapeste/mate-em-d3/15" to 3000,
    "gambito-dama-recusado/elefante/11" to 633,
    "vienense/frankenstein-dracula/10" to 76,
)

// every opponent move of the trap lines, for the record of what the engine thought of the rest of the line
// {"italiana/legal/2": -5, "italiana/legal/4": 32, "italiana/legal/6": 48, "italiana/legal/8": 198, "italiana/legal/10": 2729, "italiana/legal/12": 0, "budapeste/mate-em-d3/1": -3, "budapeste/mate-em-d3/3": -1, "budapeste/mate-em-d3/5": -9, "budapeste/mate-em-d3/7": 31, "budapeste/mate-em-d3/9": 6, "budapeste/mate-em-d3/11": 3, "budapeste/mate-em-d3/13": -6, "budapeste/mate-em-d3/15": 3000, "gambito-dama-recusado/elefante/1": 4, "gambito-dama-recusado/elefante/3": 6, "gambito-dama-recusado/elefante/5": 2, "gambito-dama-recusado/elefante/7": 0, "gambito-dama-recusado/elefante/9": -1, "gambito-dama-recusado/elefante/11": 633, "gambito-dama-recusado/elefante/13": -22, "gambito-dama-recusado/elefante/15": -1, "gambito-dama-recusado/elefante/17": -18, "vienense/frankenstein-dracula/2": 5, "vienense/frankenstein-dracula/4": 12, "vienense/frankenstein-dracula/6": 12, "vienense/frankenstein-dracula/8": 0, "vienense/frankenstein-dracula/10": 76, "vienense/frankenstein-dracula/12": -5, "vienense/frankenstein-dracula/14": -5, "vienense/frankenstein-dracula/16": 5, "vienense/frankenstein-dracula/18": 2, "vienense/frankenstein-dracula/20": -5}
