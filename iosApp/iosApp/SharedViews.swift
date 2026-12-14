import SwiftUI
import UIKit
import SharedLogic

enum SearchEntry {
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
        case .deck: "NO CARDS"
        }
    }

    @ViewBuilder var destination: some View {
        switch self {
        case .card(let card): CardDetailScreen(card: card)
        case .deck(let deck): DeckDetailScreen(deck: deck)
        }
    }
}

struct SearchResultsList: View {
    let entries: [SearchEntry]
    let emptyMessage: String

    var body: some View {
        if entries.isEmpty {
            Text(emptyMessage)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            ScrollView {
                LazyVStack(spacing: 8) {
                    ForEach(entries, id: \.id) { entry in
                        NavigationLink(destination: entry.destination) {
                            HStack(spacing: 14) {
                                LocalImage(
                                    path: entry.imagePath,
                                    placeholder: entry.placeholder,
                                    height: 72,
                                    contentMode: .fill,
                                    fixedWidth: 72
                                )
                                Text(entry.name)
                                    .foregroundStyle(.primary)
                                    .lineLimit(2)
                                Spacer()
                            }
                            .padding(8)
                            .background(Color(uiColor: .secondarySystemBackground))
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal)
            }
        }
    }
}

struct LibraryTile: View {
    let name: String
    let imagePath: String?
    let placeholder: String

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            LocalImage(path: imagePath, placeholder: placeholder, height: 150, contentMode: .fill)
            Text(name)
                .font(.body)
                .foregroundStyle(.primary)
                .lineLimit(2)
                .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
        }
        .background(Color(uiColor: .secondarySystemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        .shadow(color: .black.opacity(0.12), radius: 2, y: 1)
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
    let path: String?
    let placeholder: String
    let height: CGFloat
    let contentMode: ContentMode
    var fixedWidth: CGFloat? = nil

    var body: some View {
        Group {
            if let path, let image = UIImage(contentsOfFile: path) {
                Image(uiImage: image).resizable().aspectRatio(contentMode: contentMode)
            } else {
                ZStack {
                    Color(uiColor: .tertiarySystemFill)
                    Text(placeholder).font(.caption.weight(.semibold)).foregroundStyle(.secondary)
                }
            }
        }
        .frame(width: fixedWidth, height: height)
        .frame(maxWidth: fixedWidth == nil ? .infinity : nil)
        .clipped()
    }
}

struct FloatingAddButton: View {
    let accessibilityLabel: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "plus")
                .font(.title2.weight(.semibold))
                .foregroundStyle(.white)
                .frame(width: 56, height: 56)
                .background(Color.accentColor)
                .clipShape(Circle())
                .shadow(radius: 4, y: 2)
        }
        .accessibilityLabel(accessibilityLabel)
    }
}

enum ImagePickerSource: String, Identifiable {
    case camera
    case library

    var id: String { rawValue }
    var uiKitSource: UIImagePickerController.SourceType { self == .camera ? .camera : .photoLibrary }
}

struct ImagePicker: UIViewControllerRepresentable {
    @Environment(\.dismiss) private var dismiss
    let sourceType: UIImagePickerController.SourceType
    let onImage: (UIImage) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = sourceType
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
