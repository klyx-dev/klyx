;(() => {
  eruda.init({ tool: ['console', 'elements', 'network', 'resources', 'sources'] })
  eruda.add({
    name: 'styles',
    init(panel) {
      this._$el = panel
      const sheet = document.createElement('style')
      panel.html(`
        <div style="display:flex;flex-direction:column;height:100%;padding:12px;gap:10px">
          <label for="preview-css">Live CSS · Changes last until reload</label>
          <textarea id="preview-css" spellcheck="false" autocapitalize="off"
            placeholder="body { background: lavender; }"
            style="flex:1;min-height:60px;width:100%;padding:10px;border:1px solid #888;border-radius:6px;font:16px/1.5 monospace;color:inherit;background:transparent"></textarea>
          <button type="button" style="align-self:flex-end;padding:8px 16px;color:inherit;border:1px solid #888;border-radius:6px">Reset CSS</button>
        </div>
      `)
      const input = panel.find('textarea').get(0)
      input.addEventListener('input', () => {
        if (!sheet.isConnected) document.head.appendChild(sheet)
        sheet.textContent = input.value
      })
      panel.find('button').on('click', () => {
        input.value = ''
        sheet.textContent = ''
      })
    }
  })
})()
