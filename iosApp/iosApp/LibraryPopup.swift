import SwiftUI

enum LibraryPopup {
    case about
    case actions(CGRect, edit: () -> Void, delete: () -> Void)
}

private struct LibraryPopupKey: EnvironmentKey {
    static let defaultValue: (LibraryPopup) -> Void = { _ in }
}

extension EnvironmentValues {
    var showLibraryPopup: (LibraryPopup) -> Void {
        get { self[LibraryPopupKey.self] }
        set { self[LibraryPopupKey.self] = newValue }
    }
}

// Present above the tab and navigation bars so the backdrop covers both.
struct LibraryPopupHost: ViewModifier {
    @Environment(\.libraryTheme) private var theme
    @State private var popup: LibraryPopup?

    func body(content: Content) -> some View {
        content
            .environment(\.showLibraryPopup) { popup = $0 }
            .accessibilityHidden(popup != nil)
            .overlay {
                Color.black.opacity(popup == nil ? 0 : 0.38)
                    .ignoresSafeArea()
                    .animation(.easeInOut(duration: 0.2), value: popup != nil)
                    .onTapGesture(perform: dismiss)
                    .allowsHitTesting(popup != nil)
                    .accessibilityHidden(true)
                if let popup {
                    GeometryReader { proxy in
                        switch popup {
                        case .about:
                            AboutDialog(onBack: dismiss)
                                .frame(maxWidth: 288)
                                .background(panel, in: RoundedRectangle(cornerRadius: 24))
                                .padding(16)
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                        case .actions(let anchor, let edit, let delete):
                            let bounds = proxy.frame(in: .global)
                            let width = min(216, bounds.width - 16)
                            let height: CGFloat = 97
                            let x = min(max(8, anchor.maxX - bounds.minX - width), bounds.width - width - 8)
                            let below = anchor.maxY - bounds.minY
                            let y = below + height < bounds.height - 8 ? below : anchor.minY - bounds.minY - height
                            VStack(spacing: 0) {
                                action("Edit", icon: "pencil", perform: edit)
                                Divider()
                                action("Delete", icon: "trash", perform: delete).foregroundStyle(.red)
                            }
                            .frame(width: width, height: height)
                            .background(panel, in: RoundedRectangle(cornerRadius: 16))
                            .offset(x: x, y: max(8, min(y, bounds.height - height - 8)))
                        }
                    }
                    .accessibilityAddTraits(.isModal)
                    .accessibilityAction(.escape, dismiss)
                }
            }
    }

    private var panel: Color { theme.background == nil ? Color(uiColor: .systemBackground) : theme.panel }

    private func dismiss() { popup = nil }

    private func action(_ title: String, icon: String, perform: @escaping () -> Void) -> some View {
        Button {
            dismiss()
            perform()
        } label: {
            HStack {
                Text(title)
                Spacer()
                Image(systemName: icon)
            }
            .padding(.horizontal, 16)
            .frame(height: 48)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
