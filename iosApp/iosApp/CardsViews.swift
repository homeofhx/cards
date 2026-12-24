import SwiftUI
import UIKit
import SharedLogic

struct CardsScreen: View {
    @EnvironmentObject private var model: CardsAppModel
    @State private var showingEditor = false
    @State private var showingAbout = false
    @State private var cardToEdit: Card?
    @State private var cardToDelete: Card?
    @State private var searchText = ""
    private let columns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible()),
    ]

    private var searchResults: [Card] {
        let query = searchText.trimmingCharacters(in: .whitespacesAndNewlines)
        return model.cards.filter { $0.name.localizedCaseInsensitiveContains(query) }
    }

    var body: some View {
        Group {
            if !searchText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                SearchResultsList(
                    entries: searchResults.map(LibraryItem.card),
                    emptyMessage: "No cards found"
                )
            } else if model.cards.isEmpty {
                Text("No Cards")
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                ScrollView {
                    LazyVGrid(columns: columns, spacing: 12) {
                        ForEach(model.cards, id: \.id) { card in
                            LibraryDetailLink(item: .card(card)) {
                                LibraryTile(name: card.name, imagePath: card.imagePath, placeholder: "NO PHOTO")
                            }
                            .contextMenu {
                                Button {
                                    cardToEdit = card
                                    showingEditor = true
                                } label: {
                                    Label("Edit", systemImage: "pencil")
                                }
                                Button(role: .destructive) {
                                    cardToDelete = card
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
            "Do you really want to delete this card? You can't undo this operation!",
            item: $cardToDelete,
            onDelete: model.delete
        )
        .navigationTitle("Cards")
        .librarySearch(text: $searchText, prompt: "Search cards")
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
            FloatingAddButton(accessibilityLabel: "Add Card") {
                cardToEdit = nil
                showingEditor = true
            }
            .padding()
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
            LibraryDetailBar(title: card.name, onBack: onBack)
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
    @EnvironmentObject private var model: CardsAppModel
    @Environment(\.dismiss) private var dismiss
    private let card: Card?
    @State private var name: String
    @State private var note: String
    @State private var imagePath: String?
    @State private var showingScanner = false
    @State private var showingGallery = false

    init(card: Card?) {
        self.card = card
        _name = State(initialValue: card?.name ?? "")
        _note = State(initialValue: card?.note ?? "")
        _imagePath = State(initialValue: card?.imagePath)
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                LocalImage(path: imagePath, placeholder: "NO PHOTO", height: 200, contentMode: .fit)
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
                        completion: dismiss.callAsFunction
                    )
                }
                .buttonStyle(.borderedProminent)
                .frame(maxWidth: .infinity)
                .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            .padding()
        }
        .navigationTitle(card == nil ? "Add Card" : "Edit Card")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Cancel") { dismiss() }
            }
        }
        .fullScreenCover(isPresented: $showingScanner) {
            CardScanner { imagePath = $0 }
        }
        .sheet(isPresented: $showingGallery) {
            ImagePicker { image in
                imagePath = ImageStore.save(image)
            }
        }
    }
}
