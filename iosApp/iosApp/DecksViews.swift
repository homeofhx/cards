import SwiftUI
import UIKit
import SharedLogic

struct DecksScreen: View {
    @EnvironmentObject private var model: CardsAppModel
    @State private var showingEditor = false
    @State private var showingAbout = false
    @State private var deckToEdit: Deck?
    @State private var deckToDelete: Deck?
    @State private var searchText = ""
    private let columns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible()),
    ]

    private var searchResults: [Deck] {
        let query = searchText.trimmingCharacters(in: .whitespacesAndNewlines)
        return model.decks.filter { $0.name.localizedCaseInsensitiveContains(query) }
    }

    var body: some View {
        Group {
            if !searchText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                SearchResultsList(
                    entries: searchResults.map(LibraryItem.deck),
                    emptyMessage: "No decks found"
                )
            } else if model.decks.isEmpty {
                Text("No Decks")
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVGrid(columns: columns, spacing: 12) {
                        ForEach(model.decks, id: \.id) { deck in
                            LibraryDetailLink(item: .deck(deck)) {
                                LibraryTile(
                                    name: deck.name,
                                    imagePath: deck.cards.first?.imagePath,
                                    placeholder: deck.cards.isEmpty ? "NO CARDS" : "NO PHOTO"
                                )
                            }
                            .contextMenu {
                                Button {
                                    deckToEdit = deck
                                    showingEditor = true
                                } label: {
                                    Label("Edit", systemImage: "pencil")
                                }
                                Button(role: .destructive) {
                                    deckToDelete = deck
                                } label: {
                                    Label("Delete", systemImage: "trash")
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                }
            }
        }
        .confirmDeletion(
            "Do you really want to delete this deck? You can't undo this operation!",
            item: $deckToDelete,
            onDelete: model.delete
        )
        .navigationTitle("Decks")
        .librarySearch(text: $searchText, prompt: "Search decks")
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                BackupRestoreMenu {
                    showingAbout = true
                }
            }
        }
        .background {
            NavigationLink(
                destination: AboutScreen(),
                isActive: $showingAbout,
                label: { EmptyView() }
            )
            .hidden()
        }
        .overlay(alignment: .bottomTrailing) {
            FloatingAddButton(accessibilityLabel: "Add Deck") {
                deckToEdit = nil
                showingEditor = true
            }
            .padding()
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
    let deck: Deck
    let coverAnchor: CardPhotoAnchor
    let artworkOpacity: Double
    let chromeOpacity: Double
    let onBack: () -> Void
    private let columns = [GridItem(.adaptive(minimum: 120), spacing: 10)]

    var body: some View {
        VStack(spacing: 0) {
            LibraryDetailBar(title: deck.name, onBack: onBack)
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
                    Text(deck.cards.isEmpty ? "No cards in this deck" : "Cards in this deck")
                        .font(.headline)
                        .foregroundStyle(.tint)
                        .opacity(chromeOpacity)
                    LazyVGrid(columns: columns, spacing: 10) {
                        ForEach(deck.cards, id: \.id) { card in
                            cardTile(card, isCover: card.id == deck.cards.first?.id)
                        }
                    }
                }
                .padding()
            }
        }
    }

    private func cardTile(_ card: Card, isCover: Bool) -> some View {
        LibraryDetailLink(item: .card(card)) {
            VStack(alignment: .leading, spacing: 0) {
                LocalImage(path: card.imagePath, placeholder: "NO PHOTO", height: 120, contentMode: .fill)
                    .cardSourcePhoto()
                    .background {
                        if isCover { CardPhotoAnchorView(anchor: coverAnchor) }
                    }
                    .opacity(isCover ? artworkOpacity : chromeOpacity)
                Text(card.name)
                    .font(.subheadline)
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .padding(8)
                    .opacity(chromeOpacity)
            }
            .background(Color(uiColor: .secondarySystemBackground).opacity(chromeOpacity))
            .clipShape(RoundedRectangle(cornerRadius: 10))
        }
    }
}

struct DeckEditorScreen: View {
    @EnvironmentObject private var model: CardsAppModel
    @Environment(\.dismiss) private var dismiss
    private let deck: Deck?
    @State private var name: String
    @State private var description: String
    @State private var selectedIds: Set<Int64>
    private let columns = [GridItem(.adaptive(minimum: 100), spacing: 8)]

    init(deck: Deck?) {
        self.deck = deck
        _name = State(initialValue: deck?.name ?? "")
        _description = State(initialValue: deck?.description_ ?? "")
        _selectedIds = State(initialValue: Set(deck?.cards.map(\.id) ?? []))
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
                    completion: dismiss.callAsFunction
                )
            }
            .buttonStyle(.borderedProminent)
            .frame(maxWidth: .infinity)
            .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
        .padding()
        .navigationTitle(deck == nil ? "Add Deck" : "Edit Deck")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Cancel") { dismiss() }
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
            .background(selected ? Color.accentColor.opacity(0.2) : Color(uiColor: .secondarySystemBackground))
            .clipShape(RoundedRectangle(cornerRadius: 10))
        }
        .buttonStyle(.plain)
    }
}
