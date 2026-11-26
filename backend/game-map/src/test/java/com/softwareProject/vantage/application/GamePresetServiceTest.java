package com.softwareProject.vantage.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.softwareProject.vantage.application.exceptions.PresetAccessDeniedException;
import com.softwareProject.vantage.application.exceptions.PresetNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.softwareProject.vantage.domain.model.DefaultGamePresets;
import com.softwareProject.vantage.domain.model.GamePreset;
import com.softwareProject.vantage.domain.model.GameSettings;
import com.softwareProject.vantage.domain.model.LocationAccuracy;
import com.softwareProject.vantage.domain.model.LocationVisibility;
import com.softwareProject.vantage.domain.model.PlayerId;
import com.softwareProject.vantage.domain.repository.GamePresetRepository;

class GamePresetServiceTest {

    private static final PlayerId HOST = new PlayerId(1);
    private static final PlayerId OTHER_HOST = new PlayerId(2);

    private FakePresets presets;
    private GamePresetService service;

    @BeforeEach
    void setUp() {
        presets = new FakePresets();
        service = new GamePresetService(presets);
    }

    @Nested
    class Create {

        @Test
        void theNewPresetBelongsToTheHost() {
            GamePreset created = service.createPreset(HOST, "Night Ops", settings());

            assertThat(created.getId()).isNotNull();
            assertThat(created.getHostId()).isEqualTo(HOST);
            assertThat(presets.findById(created.getId())).isPresent();
        }

        @Test
        void aNameIsRequired() {
            assertThatThrownBy(() -> service.createPreset(HOST, "   ", settings()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("name is required");
            assertThat(presets.byId).isEmpty();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("com.softwareProject.vantage.application.GamePresetServiceTest#invalidSettings")
        void invalidSettingsAreRejectedAndNothingIsSaved(String description, Consumer<GameSettings> breakIt) {
            GameSettings settings = settings();
            breakIt.accept(settings);

            assertThatThrownBy(() -> service.createPreset(HOST, "Broken", settings))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(presets.byId).isEmpty();
        }
    }

    @Nested
    class Read {

        @Test
        void aHostSeesTheDefaultsFirstAndThenOnlyTheirOwnPresets() {
            GamePreset mine = service.createPreset(HOST, "Mine", settings());
            service.createPreset(OTHER_HOST, "Theirs", settings());
            GamePreset aDefault = saveDefault("Classic");

            assertThat(service.getAvailablePresets(HOST))
                    .extracting(GamePreset::getId)
                    .containsExactly(aDefault.getId(), mine.getId());
        }

        @Test
        void aHostCannotOpenAnotherHostsPreset() {
            GamePreset theirs = service.createPreset(OTHER_HOST, "Theirs", settings());

            assertThatThrownBy(() -> service.getPreset(theirs.getId(), HOST))
                    .isInstanceOf(PresetAccessDeniedException.class);
        }

        @Test
        void anUnknownPresetIsNotFound() {
            assertThatThrownBy(() -> service.getPreset(999L, HOST)).isInstanceOf(PresetNotFoundException.class);
        }
    }

    @Nested
    class Update {

        @Test
        void aHostCanRenameAndRetuneTheirPreset() {
            GamePreset mine = service.createPreset(HOST, "Draft", settings());
            GameSettings changed = settings();
            changed.setPlayerLimit(20);

            service.updatePreset(mine.getId(), HOST, "Final", changed);

            GamePreset stored = presets.findById(mine.getId()).orElseThrow();
            assertThat(stored.getName()).isEqualTo("Final");
            assertThat(stored.getHostId()).isEqualTo(HOST);
            assertThat(stored.getSettings().getPlayerLimit()).isEqualTo(20);
        }

        @Test
        void defaultsCannotBeEdited() {
            GamePreset aDefault = saveDefault("Classic");

            assertThatThrownBy(() -> service.updatePreset(aDefault.getId(), HOST, "Mine now", settings()))
                    .isInstanceOf(PresetAccessDeniedException.class);
            assertThat(presets.findById(aDefault.getId()).orElseThrow().hasOwner()).isFalse();
        }

        @Test
        void anotherHostsPresetCannotBeEdited() {
            GamePreset theirs = service.createPreset(OTHER_HOST, "Theirs", settings());

            assertThatThrownBy(() -> service.updatePreset(theirs.getId(), HOST, "Stolen", settings()))
                    .isInstanceOf(PresetAccessDeniedException.class);
            assertThat(presets.findById(theirs.getId()).orElseThrow().getName()).isEqualTo("Theirs");
        }
    }

    @Nested
    class Delete {

        @Test
        void aHostCanDeleteTheirOwnPreset() {
            GamePreset mine = service.createPreset(HOST, "Mine", settings());

            service.deletePreset(mine.getId(), HOST);

            assertThat(presets.findById(mine.getId())).isEmpty();
        }

        @Test
        void defaultsCannotBeDeleted() {
            GamePreset aDefault = saveDefault("Classic");

            assertThatThrownBy(() -> service.deletePreset(aDefault.getId(), HOST))
                    .isInstanceOf(PresetAccessDeniedException.class);
            assertThat(presets.findById(aDefault.getId())).isPresent();
        }

        @Test
        void anotherHostsPresetCannotBeDeleted() {
            GamePreset theirs = service.createPreset(OTHER_HOST, "Theirs", settings());

            assertThatThrownBy(() -> service.deletePreset(theirs.getId(), HOST))
                    .isInstanceOf(PresetAccessDeniedException.class);
            assertThat(presets.findById(theirs.getId())).isPresent();
        }
    }

    @Nested
    class SyncDefaults {

        @Test
        void aStoredDefaultKeepsItsIdButTakesTheCataloguesSettings() {
            GameSettings stale = settings();
            stale.setPlayerLimit(3);
            GamePreset stored = presets.save(new GamePreset(null, DefaultGamePresets.HARDCORE, null, stale));

            service.syncDefaultPresets();

            GamePreset refreshed = presets.findDefaultByName(DefaultGamePresets.HARDCORE).orElseThrow();
            assertThat(refreshed.getId()).isEqualTo(stored.getId());
            assertThat(refreshed.getSettings().getPlayerLimit()).isNotEqualTo(3);
            assertThat(presets.findDefaults()).hasSize(DefaultGamePresets.all().size());
        }

        @Test
        void retiredDefaultsAreRemovedAndHostsPresetsAreLeftAlone() {
            presets.save(new GamePreset(null, "Retired Mode", null, settings()));
            GamePreset custom = service.createPreset(HOST, "Retired Mode", settings());

            service.syncDefaultPresets();

            assertThat(presets.findDefaultByName("Retired Mode")).isEmpty();
            assertThat(presets.findById(custom.getId())).isPresent();
        }
    }

    // ---- test data ------------------------------------------------------------------------------

    static Stream<Arguments> invalidSettings() {
        return Stream.of(
                Arguments.of("too many players", (Consumer<GameSettings>) s -> s.setPlayerLimit(GameSettings.MAX_PLAYERS + 1)),
                Arguments.of("teams bigger than the game", (Consumer<GameSettings>) s -> s.setTeamSize(s.getPlayerLimit() + 1)),
                Arguments.of("accuracy out of range", (Consumer<GameSettings>) s ->
                        s.setLocationAccuracy(new LocationAccuracy(GameSettings.MAX_LOCATION_ACCURACY + 1))));
    }

    private static GameSettings settings() {
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(LocationVisibility.TEAM_ONLY);
        settings.setPlayerLimit(10);
        settings.setTeamSize(5);
        return settings;
    }

    private GamePreset saveDefault(String name) {
        return presets.save(new GamePreset(null, name, null, settings()));
    }

    // ---- fakes ----------------------------------------------------------------------------------

    /** Keeps presets in insertion order and hands out ids like the database does. */
    private static final class FakePresets implements GamePresetRepository {
        private final Map<Long, GamePreset> byId = new LinkedHashMap<>();
        private long nextId = 1;

        @Override public GamePreset save(GamePreset preset) {
            Long id = preset.getId() == null ? nextId++ : preset.getId();
            GamePreset stored = new GamePreset(id, preset.getName(), preset.getHostId(), preset.getSettings());
            byId.put(id, stored);
            return stored;
        }
        @Override public Optional<GamePreset> findById(Long id) { return Optional.ofNullable(byId.get(id)); }
        @Override public List<GamePreset> findAll() { return List.copyOf(byId.values()); }
        @Override public List<GamePreset> findByHostId(PlayerId hostId) {
            return byId.values().stream().filter(preset -> preset.belongsTo(hostId)).toList();
        }
        @Override public List<GamePreset> findDefaults() {
            return byId.values().stream().filter(preset -> !preset.hasOwner()).toList();
        }
        @Override public Optional<GamePreset> findDefaultByName(String name) {
            return findDefaults().stream().filter(preset -> preset.getName().equals(name)).findFirst();
        }
        @Override public void deleteById(Long id) { byId.remove(id); }
    }
}
