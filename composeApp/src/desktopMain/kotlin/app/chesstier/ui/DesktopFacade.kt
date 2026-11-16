package app.chesstier.ui

import kotlin.random.Random
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard

actual fun createDefaultFacade(): TrainingFacade = TrainingFacade(board = MockChessnutBoard(), writer = createDefaultCoachWriter(Random.Default), random = Random.Default, puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::readLessonPack, visualPause = true)
