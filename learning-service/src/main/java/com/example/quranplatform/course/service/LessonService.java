package com.example.quranplatform.course.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.BlockInput;
import com.example.quranplatform.course.dto.BookmarkDto;
import com.example.quranplatform.course.dto.BookmarkRequest;
import com.example.quranplatform.course.dto.LessonDetailDto;
import com.example.quranplatform.course.dto.NoteDto;
import com.example.quranplatform.course.dto.NoteRequest;
import com.example.quranplatform.course.dto.ProgressDto;
import com.example.quranplatform.course.dto.ProgressRequest;

import java.util.List;
import java.util.UUID;

public interface LessonService {
    LessonDetailDto getLesson(CurrentUser actor, UUID lessonId);
    LessonDetailDto replaceBlocks(CurrentUser actor, UUID lessonId, Long expectedVersion, List<BlockInput> blocks);
    ProgressDto saveProgress(CurrentUser actor, UUID lessonId, ProgressRequest req);
    ProgressDto getProgress(CurrentUser actor, UUID lessonId);
    BookmarkDto addBookmark(CurrentUser actor, UUID lessonId, BookmarkRequest req);
    List<BookmarkDto> listBookmarks(CurrentUser actor, UUID lessonId);
    void deleteBookmark(CurrentUser actor, UUID bookmarkId);
    NoteDto addNote(CurrentUser actor, UUID lessonId, NoteRequest req);
    List<NoteDto> listNotes(CurrentUser actor, UUID lessonId);
    void deleteNote(CurrentUser actor, UUID noteId);
}
