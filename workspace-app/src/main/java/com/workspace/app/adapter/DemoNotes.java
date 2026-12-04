package com.workspace.app.adapter;

import com.workspace.core.notes.domain.Note;
import com.workspace.core.notes.domain.NoteColor;
import com.workspace.core.notes.port.NoteRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

public final class DemoNotes {

    private DemoNotes() {
    }

    public static void populateDemoSeed(NoteRepository repository, Clock clock) {
        Objects.requireNonNull(repository, "NoteRepository null olamaz.");
        Objects.requireNonNull(clock, "Clock null olamaz.");

        LocalDateTime baseTime = LocalDateTime.now(clock);

        Note welcomeNote = Note.createNew(
                "Personal Workspace'e Hoş Geldin",
                "Bu alan günlük notların ve hızlı fikirlerin için tasarlandı.\n" +
                        "Metin içine #fikir veya #plan gibi etiketler yazarak otomatik gruplama yapabilirsin.",
                NoteColor.SKY,
                baseTime.minusHours(2)
        );
        welcomeNote.pin(baseTime.minusHours(2));

        Note untitledQuickNote = Note.createNew(
                null,
                "Aylık bütçe kontrolü: 12.500 + 18% KDV hesabı yapılacak #finans #hesap",
                NoteColor.EMERALD,
                baseTime.minusHours(1)
        );

        Note architectureNote = Note.createNew(
                "Mimari Hatırlatma",
                "workspace-core yalnızca saf Java sınıflarından oluşur; UI ve depolama adaptörleri workspace-app katmanında yaşar. #mimari #java",
                NoteColor.DEFAULT,
                baseTime.minusMinutes(15)
        );

        repository.save(welcomeNote);
        repository.save(untitledQuickNote);
        repository.save(architectureNote);
    }
}
