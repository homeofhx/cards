import SwiftUI
import UIKit
import SharedLogic

extension View {
    func libraryBackground(default fallback: Color = .clear) -> some View {
        modifier(LibraryBackground(fallback: fallback))
    }

    func confirmDeletion<Item>(
        _ message: String,
        item: Binding<Item?>,
        onDelete: @escaping (Item) -> Void
    ) -> some View {
        alert(
            "",
            isPresented: Binding(
                get: { item.wrappedValue != nil },
                set: { if !$0 { item.wrappedValue = nil } }
            ),
            presenting: item.wrappedValue
        ) { selectedItem in
            Button("Cancel", role: .cancel) {}
            Button("Delete", role: .destructive) { onDelete(selectedItem) }
        } message: { _ in
            Text(message)
        }
    }
}

private struct LibraryBackground: ViewModifier {
    @Environment(\.libraryTheme) private var theme
    let fallback: Color

    func body(content: Content) -> some View {
        let page = content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(theme.background ?? fallback, ignoresSafeAreaEdges: .all)
        if #available(iOS 16, *) {
            let bar = theme.background.map { AnyShapeStyle($0) } ?? AnyShapeStyle(.bar)
            page.toolbarBackground(bar, for: .navigationBar, .tabBar)
        } else {
            page
        }
    }
}

enum LibraryItem {
    case card(Card)
    case deck(Deck)

    var id: String {
        switch self {
        case .card(let card): "card-\(card.id)"
        case .deck(let deck): "deck-\(deck.id)"
        }
    }

    var name: String {
        switch self {
        case .card(let card): card.name
        case .deck(let deck): deck.name
        }
    }

    var imagePath: String? {
        switch self {
        case .card(let card): card.imagePath
        case .deck(let deck): deck.cards.first?.imagePath
        }
    }

    var placeholder: String {
        switch self {
        case .card: "NO PHOTO"
        case .deck(let deck): deck.cards.isEmpty ? "NO CARDS" : "NO PHOTO"
        }
    }
}

struct SearchResultsList: View {
    @Binding var barsHidden: Bool
    @Environment(\.libraryTheme) private var theme
    let entries: [LibraryItem]
    let emptyMessage: String

    var body: some View {
        if entries.isEmpty {
            Text(emptyMessage)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            LibraryScrollView(barsHidden: $barsHidden) {
                LazyVStack(spacing: 8) {
                    ForEach(entries, id: \.id) { entry in
                        LibraryDetailLink(item: entry) {
                            row(entry)
                        }
                    }
                }
                .padding(.horizontal)
                .padding(.bottom, barsHidden ? 0 : 72)
            }
        }
    }

    private func row(_ entry: LibraryItem) -> some View {
        HStack(spacing: 14) {
            LocalImage(
                path: entry.imagePath,
                placeholder: entry.placeholder,
                height: 72,
                contentMode: .fill,
                fixedWidth: 72
            )
            .cardSourcePhoto()
            Text(entry.name)
                .foregroundStyle(.primary)
                .lineLimit(2)
            Spacer()
        }
        .padding(8)
        .background(theme.panel)
        .clipShape(RoundedRectangle(cornerRadius: 10))
    }
}

struct LibraryGrid<Entry, Tile: View>: View {
    let entries: [Entry]
    let id: KeyPath<Entry, Int64>
    let item: (Entry) -> LibraryItem
    let columns: Int
    let imageHeight: CGFloat?
    var spacing: CGFloat = 12
    var addition: Binding<LibraryAddition?> = .constant(nil)
    @Environment(\.libraryScrollProxy) private var scroll
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var arrived = false
    @ViewBuilder let tile: (Entry, LocalImage) -> Tile

    private var addedIndex: Int? {
        guard let added = addition.wrappedValue else { return nil }
        return entries.firstIndex { $0[keyPath: id] == added.id }
    }

    var body: some View {
        grid.task(id: addedIndex) {
            guard let index = addedIndex, let added = addition.wrappedValue else { return }
            // In photo-only grids the lazy scroll targets are rows, each containing several tiles.
            if imageHeight == nil {
                scroll?.scrollTo(index / columns, anchor: .center)
            } else {
                scroll?.scrollTo(added.id, anchor: .center)
            }
            do {
                try await Task.sleep(nanoseconds: 140_000_000)
                if !reduceMotion {
                    withAnimation(.easeInOut(duration: 0.43)) { arrived = true }
                    try await Task.sleep(nanoseconds: 450_000_000)
                }
                addition.wrappedValue = nil
                arrived = false
            } catch { return }
        }
    }

    @ViewBuilder private var grid: some View {
        if imageHeight != nil {
            let column = GridItem(.flexible(), spacing: spacing, alignment: .top)
            LazyVGrid(columns: Array(repeating: column, count: columns), spacing: spacing) {
                ForEach(entries, id: id) { entry in
                    gridTile(entry, photo(entry))
                }
            }
        } else {
            let addedRow = addedIndex.map { $0 / columns }
            LazyVStack(spacing: spacing) {
                ForEach(0..<((entries.count + columns - 1) / columns), id: \.self) { row in
                    photoRow(start: row * columns)
                        .zIndex(addedRow == row ? 1 : 0)
                }
            }
        }
    }

    private func gridTile(_ entry: Entry, _ photo: LocalImage) -> some View {
        let added = addition.wrappedValue
        let isNew = added?.id == entry[keyPath: id]
        return tile(entry, photo)
            .modifier(ArrivingTile(origin: isNew && !arrived && !reduceMotion ? added?.origin : nil))
            .zIndex(isNew ? 1 : 0)
    }

    private func photo(_ entry: Entry) -> LocalImage {
        let value = item(entry)
        return LocalImage(path: value.imagePath, placeholder: value.placeholder, height: imageHeight, contentMode: .fill)
    }

    private func photoRow(start: Int) -> some View {
        let row = entries[start..<min(start + columns, entries.count)]
        let photos = row.map { (id: $0[keyPath: id], entry: $0, image: photo($0)) }
        // The sum of the aspect ratios determines the common height once the
        // gaps are removed. Reserve empty columns in an incomplete final row.
        let aspect = photos.reduce(CGFloat.zero) { $0 + $1.image.aspect } * CGFloat(columns) / CGFloat(row.count)
        return Color.clear
            .aspectRatio(aspect, contentMode: .fit)
            .padding(.trailing, CGFloat(columns - 1) * spacing)
            .overlay {
                GeometryReader { geometry in
                    HStack(spacing: spacing) {
                        ForEach(photos, id: \.id) { value in
                            gridTile(value.entry, value.image)
                                .frame(width: geometry.size.height * value.image.aspect, height: geometry.size.height)
                        }
                    }
                }
            }
    }
}

struct LibraryTile: View {
    @Environment(\.showLibraryPopup) private var showPopup
    @Environment(\.libraryTheme) private var theme
    let item: LibraryItem
    let photo: LocalImage
    let onEdit: () -> Void
    let onDelete: () -> Void

    var body: some View {
        LibraryDetailLink(item: item) {
            VStack(alignment: .leading, spacing: 0) {
                photo.cardSourcePhoto()
                if photo.height != nil {
                    Text(item.name)
                        .font(.body)
                        .foregroundStyle(.primary)
                        .lineLimit(2)
                        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                        .padding(.leading, 10)
                        .padding(.trailing, 44)
                        .padding(.vertical, 6)
                }
            }
            .background(theme.panel)
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            .shadow(color: .black.opacity(0.12), radius: 2, y: 1)
        }
        .contextMenu { actions }
        .overlay(alignment: .bottomTrailing) {
            GeometryReader { proxy in
                Button {
                    showPopup(.actions(proxy.frame(in: .global), edit: onEdit, delete: onDelete))
                } label: {
                    Image(systemName: "ellipsis")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(photo.height == nil ? Color.white : Color.primary)
                        .frame(width: 30, height: 30)
                        .background(photo.height == nil ? Color.black.opacity(0.6) : .clear, in: Circle())
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel("Actions for \(item.name)")
            }
            .frame(width: 44, height: 44)
            .padding(.bottom, photo.height == nil ? 0 : 6)
        }
    }

    @ViewBuilder private var actions: some View {
        Button(action: onEdit) { Label("Edit", systemImage: "pencil") }
        Button(role: .destructive, action: onDelete) { Label("Delete", systemImage: "trash") }
    }
}

struct LabeledTextEditor: View {
    let title: String
    @Binding var text: String
    let height: CGFloat

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            TextEditor(text: $text)
                .frame(height: height)
                .padding(4)
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.secondary.opacity(0.4)))
        }
    }
}

struct LocalImage: View {
    private let image: UIImage?
    let placeholder: String
    let height: CGFloat?
    let contentMode: ContentMode
    let fixedWidth: CGFloat?

    init(path: String?, placeholder: String, height: CGFloat?, contentMode: ContentMode, fixedWidth: CGFloat? = nil) {
        image = path.flatMap { UIImage(contentsOfFile: $0) }
        self.placeholder = placeholder
        self.height = height
        self.contentMode = contentMode
        self.fixedWidth = fixedWidth
    }

    var aspect: CGFloat {
        guard let image, image.size.height > 0 else { return 0.72 }
        return image.size.width / image.size.height
    }

    var body: some View {
        Group {
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .aspectRatio(contentMode: height == nil ? .fit : contentMode)
            } else {
                Color(uiColor: .tertiarySystemFill)
                    .overlay { Text(placeholder).font(.caption.weight(.semibold)).foregroundStyle(.secondary) }
            }
        }
        .frame(width: fixedWidth, height: height)
        .frame(maxWidth: fixedWidth == nil ? .infinity : nil)
        .clipped()
    }
}

struct ImagePicker: UIViewControllerRepresentable {
    @Environment(\.dismiss) private var dismiss
    let onImage: (UIImage) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .photoLibrary
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    final class Coordinator: NSObject, UINavigationControllerDelegate, UIImagePickerControllerDelegate {
        let parent: ImagePicker

        init(parent: ImagePicker) {
            self.parent = parent
        }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            if let image = info[.originalImage] as? UIImage {
                parent.onImage(image)
            }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
        }
    }
}

enum ImageStore {
    static func save(_ image: UIImage) -> String? {
        guard let data = image.jpegData(compressionQuality: 0.9) else { return nil }

        do {
            let directory = try FileManager.default.url(
                for: .documentDirectory,
                in: .userDomainMask,
                appropriateFor: nil,
                create: true
            ).appendingPathComponent("card_images", isDirectory: true)
            try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
            let destination = directory.appendingPathComponent("card_\(UUID().uuidString).jpg")
            try data.write(to: destination, options: .atomic)
            return destination.path
        } catch {
            return nil
        }
    }
}
