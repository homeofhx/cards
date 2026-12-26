import SwiftUI

extension View {
    func librarySearch(text: Binding<String>, prompt: String, barsHidden: Bool) -> some View {
        modifier(LibrarySearch(text: text, prompt: prompt, barsHidden: barsHidden))
    }
}

private struct LibrarySearch: ViewModifier {
    @Binding var text: String
    let prompt: String
    let barsHidden: Bool

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.isLibraryDetailPresented) private var detailPresented
    @Environment(\.libraryTheme) private var theme
    @State private var isOpen = false
    @FocusState private var focused: Bool
    private let duration = 0.24

    func body(content: Content) -> some View {
        content
            .safeAreaInset(edge: .top, spacing: 0) {
                if isOpen && !barsHidden {
                    HStack(spacing: 8) {
                        Image(systemName: "magnifyingglass")
                            .foregroundStyle(.secondary)
                            .accessibilityHidden(true)
                        TextField(prompt, text: $text)
                            .focused($focused)
                            .submitLabel(.search)
                            .onSubmit { focused = false }
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 9)
                    .background(Color(uiColor: .secondarySystemFill), in: RoundedRectangle(cornerRadius: 12))
                    .padding(.horizontal, 16)
                    .padding(.vertical, 6)
                    .background(theme.background ?? Color(uiColor: .systemBackground))
                    .transition(.modifier(active: SearchReveal(progress: 0), identity: SearchReveal(progress: 1)))
                }
            }
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        if isOpen { focused = false }
                        withAnimation(reduceMotion ? nil : .easeInOut(duration: duration)) {
                            isOpen.toggle()
                        }
                    } label: {
                        Image(systemName: isOpen ? "xmark" : "magnifyingglass")
                    }
                    .accessibilityLabel(isOpen ? "Close search" : prompt)
                }
            }
            .task(id: isOpen) {
                if !reduceMotion {
                    try? await Task.sleep(nanoseconds: UInt64(duration * 1_000_000_000))
                }
                guard !Task.isCancelled else { return }
                if isOpen && !detailPresented {
                    focused = true
                } else if !isOpen {
                    text = ""
                }
            }
            .onChange(of: barsHidden) { hidden in
                if hidden { focused = false }
            }
            .onChange(of: detailPresented) { presented in
                if presented { focused = false }
            }
    }
}

private struct SearchReveal: ViewModifier, Animatable {
    var progress: CGFloat

    var animatableData: CGFloat {
        get { progress }
        set { progress = newValue }
    }

    func body(content: Content) -> some View {
        content
            .mask(alignment: .trailing) {
                GeometryReader { geometry in
                    Rectangle()
                        .frame(width: max(0, geometry.size.width * progress))
                        .frame(maxWidth: .infinity, alignment: .trailing)
                }
            }
            .opacity(min(progress * 2, 1))
    }
}
