import SwiftUI
import UIKit

private struct LibraryScrollOffset: PreferenceKey {
    static let defaultValue: CGFloat? = nil
    static func reduce(value: inout CGFloat?, nextValue: () -> CGFloat?) { value = nextValue() ?? value }
}

private struct LibraryScrollProxyKey: EnvironmentKey {
    static let defaultValue: ScrollViewProxy? = nil
}

extension EnvironmentValues {
    var libraryScrollProxy: ScrollViewProxy? {
        get { self[LibraryScrollProxyKey.self] }
        set { self[LibraryScrollProxyKey.self] = newValue }
    }
}

struct LibraryScrollView<Content: View>: View {
    @Binding var barsHidden: Bool
    var adding = false
    @ViewBuilder let content: () -> Content
    @Namespace private var viewport
    @State private var origin: CGFloat?

    var body: some View {
        ScrollViewReader { scroll in
            ScrollView {
                content()
                    .environment(\.libraryScrollProxy, scroll)
                    .background {
                        GeometryReader { proxy in
                            Color.clear.preference(
                                key: LibraryScrollOffset.self,
                                value: proxy.frame(in: .named(viewport)).minY
                            )
                        }
                    }
            }
        }
        .coordinateSpace(name: viewport)
        .onPreferenceChange(LibraryScrollOffset.self) { position in
            guard let y = position else { return }
            if adding {
                origin = y
                return
            }
            // Measure from the most recent reversal, so small corrections don't
            // bring the bars back while browsing down a long list.
            let start = origin ?? y
            if barsHidden {
                origin = min(start, y)
                if y - start >= 48 || y >= 0 {
                    origin = y
                    withAnimation(.easeInOut(duration: 0.18)) { barsHidden = false }
                }
            } else {
                origin = max(start, y)
                if start - y >= 12 && y < 0 {
                    origin = y
                    withAnimation(.easeInOut(duration: 0.18)) { barsHidden = true }
                }
            }
        }
    }
}

extension View {
    @ViewBuilder func libraryBarsHidden(_ hidden: Bool) -> some View {
        if #available(iOS 16, *) {
            toolbar(hidden ? .hidden : .automatic, for: .navigationBar, .tabBar)
        } else {
            navigationBarHidden(hidden)
                .background(LegacyTabBarVisibility(hidden: hidden))
                .ignoresSafeArea(.container, edges: hidden ? .bottom : [])
        }
    }
}

private struct LegacyTabBarVisibility: UIViewControllerRepresentable {
    let hidden: Bool

    func makeUIViewController(context: Context) -> UIViewController { UIViewController() }

    func updateUIViewController(_ controller: UIViewController, context: Context) {
        controller.tabBarController?.tabBar.isHidden = hidden
    }
}
