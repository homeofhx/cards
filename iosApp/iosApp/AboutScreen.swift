import SwiftUI

private enum AppLink {
    static let sourceCode = URL(string: "https://github.com/homeofhx/cards")!
    static let license = URL(string: "https://github.com/homeofhx/cards/blob/main/LICENSE")!
}

struct AboutScreen: View {
    private var appVersion: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "—"
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Image("AboutIcon")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 132, height: 132)
                    .accessibilityLabel("Cards app icon")
                Text("Cards")
                    .font(.largeTitle.bold())
                Text("Version \(appVersion)")
                    .font(.body)
                    .foregroundStyle(.secondary)
                Text("Copyright (c) Harry Xie")
                    .font(.callout)
                    .foregroundStyle(.secondary)
                VStack(spacing: 12) {
                    Link(destination: AppLink.sourceCode) {
                        AboutLinkRow(
                            title: "Source Code",
                            systemImage: "chevron.left.forwardslash.chevron.right"
                        )
                    }
                    Link(destination: AppLink.license) {
                        AboutLinkRow(title: "License", systemImage: "doc.text")
                    }
                }
                .padding(.top, 8)
            }
            .padding(24)
        }
        .navigationTitle("About")
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct AboutLinkRow: View {
    let title: String
    let systemImage: String

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: systemImage)
                .frame(width: 24)
            Text(title)
            Spacer()
            Image(systemName: "arrow.up.right")
                .font(.caption.weight(.semibold))
        }
        .foregroundStyle(.tint)
        .padding()
        .frame(maxWidth: .infinity)
        .background(Color(uiColor: .secondarySystemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}
