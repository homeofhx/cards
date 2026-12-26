import SwiftUI
import SharedLogic

final class CardsAppModel: ObservableObject {
    @Published var cards: [Card] = []
    @Published var decks: [Deck] = []
    @Published var errorMessage: String?

    private let store: CardsStore
    private var cardObservation: Observation?
    private var deckObservation: Observation?

    init() {
        store = CardsStoreFactory().create()
        cardObservation = store.observeCards { [weak self] cards in
            DispatchQueue.main.async {
                self?.cards = cards
            }
        }
        deckObservation = store.observeDecks { [weak self] decks in
            DispatchQueue.main.async {
                self?.decks = decks
            }
        }
    }

    deinit {
        cardObservation?.cancel()
        deckObservation?.cancel()
        store.close()
    }

    func saveCard(
        id: Int64,
        name: String,
        note: String,
        imagePath: String?,
        completion: @escaping (Int64) -> Void
    ) {
        store.saveCard(id: id, name: name, note: note, imagePath: imagePath) { [weak self] savedId, error in
            self?.handle(error) { completion(savedId.int64Value) }
        }
    }

    func delete(_ card: Card) {
        store.deleteCard(card: card) { [weak self] error in
            self?.handle(error)
        }
    }

    func saveDeck(
        id: Int64,
        name: String,
        description: String,
        cards: [Card],
        completion: @escaping (Int64) -> Void
    ) {
        store.saveDeck(id: id, name: name, description: description, cards: cards) { [weak self] savedId, error in
            self?.handle(error) { completion(savedId.int64Value) }
        }
    }

    func delete(_ deck: Deck) {
        store.deleteDeck(deck: deck) { [weak self] error in
            self?.handle(error)
        }
    }

    func createBackup(completion: @escaping (String?) -> Void) {
        store.createBackup { [weak self] contents, error in
            DispatchQueue.main.async {
                self?.errorMessage = error
                completion(contents)
            }
        }
    }

    func restoreBackup(_ contents: String, completion: @escaping (Bool) -> Void) {
        store.restoreBackup(contents: contents) { [weak self] error in
            DispatchQueue.main.async {
                self?.errorMessage = error
                completion(error == nil)
            }
        }
    }

    private func handle(_ error: String?, onSuccess: (() -> Void)? = nil) {
        DispatchQueue.main.async { [weak self] in
            self?.errorMessage = error
            if error == nil {
                onSuccess?()
            }
        }
    }
}

struct ContentView: View {
    @StateObject private var model = CardsAppModel()
    private var settings = LibrarySettings()

    var body: some View {
        let theme = settings.theme
        LibraryPresentationHost(fullscreenFirst: settings.fullscreenFirst) {
            TabView {
                NavigationView {
                    CardsScreen()
                }
                .navigationViewStyle(.stack)
                .tabItem {
                    Label("Cards", systemImage: "rectangle.stack")
                }

                NavigationView {
                    DecksScreen()
                }
                .navigationViewStyle(.stack)
                .tabItem {
                    Label("Decks", systemImage: "square.stack.3d.up")
                }
            }
        }
        .modifier(LibraryAddHost())
        .modifier(LibraryPopupHost())
        .environmentObject(model)
        .environment(\.libraryTheme, theme)
        .preferredColorScheme(settings.appearance.scheme)
        .accentColor(theme.accent)
        .tint(theme.accent)
        .alert("Something went wrong", isPresented: errorAlertIsPresented) {
            Button("OK", role: .cancel) {
                model.errorMessage = nil
            }
        } message: {
            Text(model.errorMessage ?? "Unknown error")
        }
    }

    private var errorAlertIsPresented: Binding<Bool> {
        Binding(
            get: { model.errorMessage != nil },
            set: { if !$0 { model.errorMessage = nil } }
        )
    }
}
