import SwiftUI
import UIKit
import SharedLogic

struct CardsScreen: View {
    @EnvironmentObject private var model: CardsAppModel
    @State private var showingEditor = false
    private var settings = LibrarySettings()
    @State private var cardToEdit: Card?
    @State private var cardToDelete: Card?
    @State private var searchText = ""
    @State private var barsHidden = false
    @State private var addition: LibraryAddition?

    private var searchResults: [Card] {
        let query = searchText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else { return model.cards }
        return model.cards.filter { $0.name.localizedCaseInsensitiveContains(query) }
    }

    var body: some View {
        Group {
            if !searchText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                SearchResultsList(
                    barsHidden: $barsHidden,
                    entries: searchResults.map(LibraryItem.card),
                    emptyMessage: "No cards found"
                )
            } else if model.cards.isEmpty {
                Text("No Cards")
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                LibraryScrollView(barsHidden: $barsHidden, adding: addition != nil) {
                    LibraryGrid(
                        entries: model.cards, id: \.id, item: LibraryItem.card,
                        columns: settings.density.columnCount,
                        imageHeight: settings.hideCardName ? nil : settings.density.imageHeight,
                        addition: $addition
                    ) { card, photo in
                        LibraryTile(
                            item: .card(card),
                            photo: photo,
                            onEdit: {
                                cardToEdit = card
                                showingEditor = true
                            },
                            onDelete: { cardToDelete = card }
                        )
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .padding(.bottom, barsHidden ? 0 : 72)
                }
            }
        }
        .confirmDeletion(
            "Do you really want to delete this card? You can't undo this operation!",
            item: $cardToDelete,
            onDelete: model.delete
        )
        .navigationTitle("Cards")
        .librarySearch(text: $searchText, prompt: "Search cards", barsHidden: barsHidden)
        .libraryBackground()
        .libraryMenu()
        .libraryBarsHidden(barsHidden)
        .onChange(of: searchResults.count) { _ in barsHidden = false }
        .overlay(alignment: .bottomTrailing) {
            if !barsHidden {
                FloatingAddButton(kind: .card) { saved in
                    searchText = ""
                    barsHidden = false
                    addition = saved
                }
                .padding()
            }
        }
        .sheet(isPresented: $showingEditor) {
            NavigationView {
                CardEditorScreen(card: cardToEdit)
            }
            .environmentObject(model)
        }
    }
}

struct CardDetailScreen: View {
    private let imageHeight: CGFloat = 300

    let card: Card
    let image: UIImage?
    let anchor: CardPhotoAnchor
    let artworkOpacity: Double
    let chromeOpacity: Double
    let onBack: () -> Void
    let onOpenImage: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            LibraryDetailBar(item: .card(card), onBack: onBack)
                .opacity(chromeOpacity)

            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Group {
                        if let image {
                            Button(action: onOpenImage) {
                                Image(uiImage: image)
                                    .resizable()
                                    .scaledToFit()
                                    .frame(maxWidth: .infinity)
                                    .frame(height: imageHeight)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("View full-screen image")
                        } else {
                            ZStack {
                                Color(uiColor: .tertiarySystemFill)
                                Text("NO PHOTO").font(.caption.weight(.semibold)).foregroundStyle(.secondary)
                            }
                            .frame(height: imageHeight)
                        }
                    }
                    .background(CardPhotoAnchorView(anchor: anchor))
                    .opacity(artworkOpacity)

                    VStack(alignment: .leading, spacing: 8) {
                        Text("About this card")
                            .font(.headline)
                            .foregroundStyle(.tint)
                        Text(card.note.isEmpty ? "No description" : card.note)
                            .font(.body)
                    }
                    .padding(.horizontal)
                    .opacity(chromeOpacity)
                }
            }
        }
    }
}

struct CardEditorScreen: View {
    private var settings = LibrarySettings()
    @EnvironmentObject private var model: CardsAppModel
    @Environment(\.dismiss) private var dismiss
    private let card: Card?
    private let finishAdd: ((Int64?) -> Void)?
    @State private var name: String
    @State private var note: String
    @State private var imagePath: String?
    @State private var showingScanner = false
    @State private var showingGallery = false

    init(card: Card?, finishAdd: ((Int64?) -> Void)? = nil) {
        self.finishAdd = finishAdd
        self.card = card
        _name = State(initialValue: card?.name ?? "")
        _note = State(initialValue: card?.note ?? "")
        _imagePath = State(initialValue: card?.imagePath)
    }

    private func finish(_ id: Int64?) {
        if let finishAdd { finishAdd(id) } else { dismiss() }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                if let imagePath, !imagePath.isEmpty {
                    LocalImage(path: imagePath, placeholder: "NO PHOTO", height: 200, contentMode: .fit)
                }
                HStack {
                    Button("Scan Card") {
                        showingScanner = true
                    }
                    .buttonStyle(.borderedProminent)

                    Button("Open Gallery") {
                        showingGallery = true
                    }
                    .buttonStyle(.borderedProminent)
                }
                TextField("Card Name", text: $name)
                    .textFieldStyle(.roundedBorder)
                LabeledTextEditor(title: "Card Description", text: $note, height: 100)
                Button(card == nil ? "Save Card" : "Update Card") {
                    model.saveCard(
                        id: card?.id ?? 0,
                        name: name.trimmingCharacters(in: .whitespacesAndNewlines),
                        note: note.trimmingCharacters(in: .whitespacesAndNewlines),
                        imagePath: imagePath,
                        completion: { finish($0) }
                    )
                }
                .buttonStyle(.borderedProminent)
                .frame(maxWidth: .infinity)
                .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            .padding()
        }
        .libraryBackground()
        .navigationTitle(card == nil ? "Add Card" : "Edit Card")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Cancel") { finish(nil) }
            }
        }
        .fullScreenCover(isPresented: $showingScanner) {
            CardScanner(speedUpScanning: settings.speedUpScanning) { imagePath = $0 }
        }
        .sheet(isPresented: $showingGallery) {
            ImagePicker { image in
                imagePath = ImageStore.save(image)
            }
        }
    }
}
