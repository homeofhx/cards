import SwiftUI

private enum AppLink {
    static let sourceCode = URL(string: "https://github.com/homeofhx/cards")!
    static let latestRelease = URL(string: "https://github.com/homeofhx/cards/releases/latest")!
    static let license = URL(string: "https://github.com/homeofhx/cards/blob/main/LICENSE")!
}

struct AboutDialog: View {
    let onBack: () -> Void
    @State private var contentHeight: CGFloat?

    private var appVersion: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "—"
    }

    var body: some View {
        VStack(spacing: 8) {
            ScrollView {
                VStack(spacing: 6) {
                    Image("AboutIcon")
                        .resizable()
                        .scaledToFit()
                        .frame(width: 80, height: 80)
                        .accessibilityLabel("Cards app icon")
                    Text("Cards").font(.title.bold())
                    Text("Version \(appVersion)").foregroundStyle(.secondary)
                    Text("Copyright (c) Harry Xie").font(.callout).foregroundStyle(.secondary)
                    link("Source Code", AppLink.sourceCode)
                    link("License", AppLink.license)
                    link("Get the Latest Release", AppLink.latestRelease)
                }
                .multilineTextAlignment(.center)
                .background {
                    GeometryReader { geometry in
                        Color.clear
                            .onAppear { contentHeight = geometry.size.height }
                            .onChange(of: geometry.size.height) { contentHeight = $0 }
                    }
                }
            }
            // Wrap the links and metadata, allowing scrolling on short screens.
            .frame(maxHeight: contentHeight)
            Divider()
            Button("Back", action: onBack)
                .frame(minHeight: 44)
        }
        .padding([.horizontal, .top], 20)
        .padding(.bottom, 4)
    }

    private func link(_ title: String, _ destination: URL) -> some View {
        Link(destination: destination) {
            Text(title).underline().padding(.vertical, 6)
        }
    }
}
