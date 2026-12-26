import SwiftUI
import SharedLogic
import UniformTypeIdentifiers

private extension UTType {
    static let cardsData = UTType(exportedAs: "hx.cards.cardsdata", conformingTo: .json)
}

private struct CardsDataDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.cardsData] }
    var contents: String

    init(contents: String = "") {
        self.contents = contents
    }

    init(configuration: ReadConfiguration) throws {
        let data = configuration.file.regularFileContents ?? Data()
        guard let contents = String(data: data, encoding: .utf8) else {
            throw CocoaError(.fileReadInapplicableStringEncoding)
        }
        self.contents = contents
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: Data(contents.utf8))
    }
}

extension View {
    func libraryMenu() -> some View {
        modifier(LibraryMenu())
    }
}

private struct LibraryMenu: ViewModifier {
    @State private var showingSettings = false
    @Environment(\.showLibraryPopup) private var showPopup

    func body(content: Content) -> some View {
        content
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    BackupRestoreMenu(
                        onSettings: { showingSettings = true },
                        onAbout: { showPopup(.about) }
                    )
                }
            }
            .background {
                NavigationLink(destination: SettingsScreen(), isActive: $showingSettings) { EmptyView() }
                    .hidden()
            }
    }
}

private struct BackupRestoreMenu: View {
    @EnvironmentObject private var model: CardsAppModel
    let onSettings: () -> Void
    let onAbout: () -> Void
    @State private var document = CardsDataDocument()
    @State private var showingExporter = false
    @State private var showingImporter = false
    @State private var confirmingRestore = false
    @State private var statusMessage: String?

    var body: some View {
        Menu {
            Button(action: createBackup) {
                Label("Backup", systemImage: "square.and.arrow.up")
            }
            Button(role: .destructive) {
                confirmingRestore = true
            } label: {
                Label("Restore", systemImage: "square.and.arrow.down")
            }
            Button(action: onSettings) {
                Label("Settings", systemImage: "gearshape")
            }
            Button(action: onAbout) {
                Label("About", systemImage: "info.circle")
            }
        } label: {
            Image(systemName: "ellipsis.circle")
        }
        .accessibilityLabel("More options")
        .fileExporter(
            isPresented: $showingExporter,
            document: document,
            contentType: .cardsData,
            defaultFilename: "Cards Backup"
        ) { result in
            if case .failure(let error) = result {
                model.errorMessage = error.localizedDescription
            }
        }
        .fileImporter(
            isPresented: $showingImporter,
            allowedContentTypes: [.cardsData, .json, .data],
            allowsMultipleSelection: false,
            onCompletion: importBackup
        )
        .confirmationDialog(
            "Restore backup?",
            isPresented: $confirmingRestore,
            titleVisibility: .visible
        ) {
            Button("Choose Backup", role: .destructive) {
                showingImporter = true
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This replaces all current cards, decks, and their images with the selected backup.")
        }
        .alert("Backup & Restore", isPresented: statusAlertIsPresented) {
            Button("OK", role: .cancel) {
                statusMessage = nil
            }
        } message: {
            Text(statusMessage ?? "")
        }
    }

    private var statusAlertIsPresented: Binding<Bool> {
        Binding(
            get: { statusMessage != nil },
            set: { if !$0 { statusMessage = nil } }
        )
    }

    private func createBackup() {
        model.createBackup { contents in
            guard let contents else { return }
            document = CardsDataDocument(contents: contents)
            showingExporter = true
        }
    }

    private func importBackup(_ result: Result<[URL], Error>) {
        do {
            let urls = try result.get()
            guard let url = urls.first else {
                throw CocoaError(.fileNoSuchFile)
            }
            let accessing = url.startAccessingSecurityScopedResource()
            defer {
                if accessing { url.stopAccessingSecurityScopedResource() }
            }
            let contents = try String(contentsOf: url, encoding: .utf8)
            model.restoreBackup(contents) { restored in
                if restored {
                    statusMessage = "Restore complete."
                }
            }
        } catch {
            model.errorMessage = error.localizedDescription
        }
    }
}
