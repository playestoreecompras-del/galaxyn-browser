browser.runtime.onMessage.addListener(function (msg, sender) {
  if (!msg || msg.type !== "injectZip" || !sender.tab) return;
  var tabId = sender.tab.id;
  browser.runtime.sendNativeMessage("galaxyn", { url: msg.url }).then(function (resp) {
    if (!resp) return;
    if (Array.isArray(resp.css)) {
      resp.css.forEach(function (code) {
        if (code) browser.tabs.insertCSS(tabId, { code: code }).catch(function () {});
      });
    }
    if (Array.isArray(resp.js)) {
      resp.js.forEach(function (code) {
        if (code) browser.tabs.executeScript(tabId, { code: code }).catch(function () {});
      });
    }
  }).catch(function () {});
});
