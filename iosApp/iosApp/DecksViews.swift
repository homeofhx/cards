import SwiftUI
import UIKit
import SharedLogic

struct DecksScreen: View {
    @EnvironmentObject private var model: CardsAppModel
    @State private var showingEditor = false
    private var settings = LibrarySettings()
    @State private var deckToEdit: Deck?
    @State private var deckToDelete: Deck?
    @State private var searchText = ""
    @State private var barsHidden = false
    @State private var addition: LibraryAddition?

    private var searchResults: [Deck] {
        let query = searchText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else { return model.decks }
        return model.decks.filter { $0.name.localizedCaseInsensitiveContains(query) }
    }

    var body: some View {
        Group {
            if !searchText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                SearchResultsList(
                    barsHidden: $barsHidden,
                    entries: searchResults.map(LibraryItem.deck),
                    emptyMessage: "No decks found"
                )
            } else if model.decks.isEmpty {
                Text("No Decks")
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                LibraryScrollView(barsHidden: $barsHidden, adding: addition != nil) {
                    LibraryGrid(
                        entries: model.decks, id: \.id, item: LibraryItem.deck,
                        columns: settings.density.columnCount,
                        imageHeight: settings.hideDeckName ? nil : settings.density.imageHeight,
                        addition: $addition
                    ) { deck, photo in
                        LibraryTile(
                            item: .deck(deck),
                            photo: photo,
                            onEdit: {
                                deckToEdit = deck
                                showingEditor = true
                            },
                            onDelete: { deckToDelete = deck }
                        )
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .padding(.bottom, barsHidden ? 0 : 72)
                }
            }
        }
        .confirmDeletion(
            "Do you really want to delete this deck? You can't undo this operation!",
            item: $deckToDelete,
            onDelete: model.delete
        )
        .navigationTitle("Decks")
        .librarySearch(text: $searchText, prompt: "Search decks", barsHidden: barsHidden)
        .libraryBackground()
        .libraryMenu()
        .libraryBarsHidden(barsHidden)
        .onChange(of: searchResults.count) { _ in barsHidden = false }
        .overlay(alignment: .bottomTrailing) {
            if !barsHidden {
                FloatingAddButton(kind: .deck) { saved in
                    searchText = ""
                    barsHidden = false
                    addition = saved
                }
                .padding()
            }
        }
        .sheet(isPresented: $showingEditor) {
            NavigationView {
                DeckEditorScreen(deck: deckToEdit)
            }
            .environmentObject(model)
        }
    }
}

struct DeckDetailScreen: View {
    @Environment(\.libraryTheme) private var theme
    let deck: Deck
    let coverAnchor: CardPhotoAnchor
    let artworkOpacity: Double
    let chromeOpacity: Double
    let onBack: () -> Void
    var settings = LibrarySettings()

    var body: some View {
        VStack(spacing: 0) {
            LibraryDetailBar(item: .deck(deck), onBack: onBack)
                .opacity(chromeOpacity)

            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if !deck.description_.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("About this deck")
                                .font(.headline)
                                .foregroundStyle(.tint)
                            Text(deck.description_)
                        }
                        .opacity(chromeOpacity)
                    }
                    Text(deck.cards.count == 1 ? "1 card in this deck" : "\(deck.cards.count) cards in this deck")
                        .font(.headline)
                        .foregroundStyle(.tint)
                        .opacity(chromeOpacity)
                    LibraryGrid(
                        entries: deck.cards, id: \.id, item: LibraryItem.card,
                        columns: settings.density.columnCount,
                        imageHeight: settings.hideCardName ? nil : (settings.density == .normal ? 120 : settings.density.imageHeight),
                        spacing: 10
                    ) { card, photo in
                        cardTile(card, photo: photo, isCover: card.id == deck.cards.first?.id)
                    }
                }
                .padding()
            }
        }
    }

    private func cardTile(_ card: Card, photo: LocalImage, isCover: Bool) -> some View {
        LibraryDetailLink(item: .card(card)) {
            VStack(alignment: .leading, spacing: 0) {
                photo
                    .cardSourcePhoto()
                    .background {
                        if isCover { CardPhotoAnchorView(anchor: coverAnchor) }
                    }
                    .opacity(isCover ? artworkOpacity : chromeOpacity)
                if !settings.hideCardName {
                    Text(card.name)
                        .font(.subheadline)
                        .foregroundStyle(.primary)
                        .lineLimit(1)
                        .padding(8)
                        .opacity(chromeOpacity)
                }
            }
            .background(theme.panel.opacity(chromeOpacity))
            .clipShape(RoundedRectangle(cornerRadius: 10))
        }
    }
}

struct DeckEditorScreen: View {
    @EnvironmentObject private var model: CardsAppModel
    @Environment(\.dismiss) private var dismiss
    private let deck: Deck?
    private let finishAdd: ((Int64?) -> Void)?
    @State private var name: String
    @State private var description: String
    @State private var selectedIds: Set<Int64>
    private let columns = [GridItem(.adaptive(minimum: 100), spacing: 8)]

    init(deck: Deck?, finishAdd: ((Int64?) -> Void)? = nil) {
        self.finishAdd = finishAdd
        self.deck = deck
        _name = State(initialValue: deck?.name ?? "")
        _description = State(initialValue: deck?.description_ ?? "")
        _selectedIds = State(initialValue: Set(deck?.cards.map(\.id) ?? []))
    }

    private func finish(_ id: Int64?) {
        if let finishAdd { finishAdd(id) } else { dismiss() }
    }

    var body: some View {
        VStack(spacing: 14) {
            TextField("Deck Name", text: $name)
                .textFieldStyle(.roundedBorder)
            LabeledTextEditor(title: "Deck Description", text: $description, height: 90)
            Text("Select Cards")
                .font(.headline)
                .frame(maxWidth: .infinity, alignment: .leading)
            ScrollView {
                LazyVGrid(columns: columns, spacing: 8) {
                    ForEach(model.cards, id: \.id) { card in
                        SelectableCardTile(
                            card: card,
                            selected: selectedIds.contains(card.id),
                            onToggle: { toggleSelection(card.id) }
                        )
                    }
                }
            }
            Button(deck == nil ? "Save Deck" : "Update Deck") {
                model.saveDeck(
                    id: deck?.id ?? 0,
                    name: name.trimmingCharacters(in: .whitespacesAndNewlines),
                    description: description.trimmingCharacters(in: .whitespacesAndNewlines),
                    cards: model.cards.filter { selectedIds.contains($0.id) },
                    completion: { finish($0) }
                )
            }
            .buttonStyle(.borderedProminent)
            .frame(maxWidth: .infinity)
            .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
        .padding()
        .libraryBackground()
        .navigationTitle(deck == nil ? "Add Deck" : "Edit Deck")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Cancel") { finish(nil) }
            }
        }
    }

    private func toggleSelection(_ cardId: Int64) {
        if selectedIds.contains(cardId) {
            selectedIds.remove(cardId)
        } else {
            selectedIds.insert(cardId)
        }
    }
}

private struct SelectableCardTile: View {
    @Environment(\.libraryTheme) private var theme
    let card: Card
    let selected: Bool
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            VStack(alignment: .leading, spacing: 0) {
                LocalImage(path: card.imagePath, placeholder: "NO PHOTO", height: 80, contentMode: .fill)
                HStack(spacing: 4) {
                    Text(card.name).lineLimit(2)
                    Spacer(minLength: 0)
                    if selected {
                        Image(systemName: "checkmark.circle.fill")
                    }
                }
                .font(.caption)
                .padding(6)
            }
            .foregroundStyle(.primary)
            .background(selected ? Color.accentColor.opacity(0.2) : theme.panel)
            .clipShape(RoundedRectangle(cornerRadius: 10))
        }
        .buttonStyle(.plain)
    }
}
