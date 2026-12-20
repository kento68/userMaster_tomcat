<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="model.*,java.util.*"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ page import="util.FormValueNormalizer" %>
<%@ page import="java.net.URLEncoder" %>
<%!
    /**
     * 一覧画面へDB値や入力値を表示するためのHTMLエスケープ処理。
     */
    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return FormValueNormalizer.toHalfWidthKatakana(value)
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

%>
<%
    // ------------------------------------------------------------
    // 処理概要：ユーザーマスタ一覧データをServletから受け取る
    // 目的　　：UserList Servlet、UserDAO、JSPの受け渡しを明確にする
    // ------------------------------------------------------------
    List<UserInfo> userlist = (List<UserInfo>) request.getAttribute("userlist");
    if (userlist == null) {
        userlist = new ArrayList<UserInfo>();
    }

    String err = (String) request.getAttribute("err");
    String msg = (String) request.getAttribute("msg");

    String searchKeyword = (String) request.getAttribute("searchKeyword");
    if (searchKeyword == null) {
        searchKeyword = request.getParameter("searchKeyword");
    }
    if (searchKeyword == null) {
        searchKeyword = "";
    }

    int pageSize = request.getAttribute("pageSize") == null ? 25 : (Integer) request.getAttribute("pageSize");
    int currentPage = request.getAttribute("currentPage") == null ? 1 : (Integer) request.getAttribute("currentPage");
    int totalPages = request.getAttribute("totalPages") == null ? 1 : (Integer) request.getAttribute("totalPages");
    int totalCount = request.getAttribute("totalCount") == null ? userlist.size() : (Integer) request.getAttribute("totalCount");

    // ------------------------------------------------------------
    // 処理概要：ページング用URLパラメータを準備する
    // 目的　　：検索条件、ページ番号、表示件数をページ移動・削除・CSV後も維持する
    // 注意点　：URLへ出力する検索条件はUTF-8でエンコードし、日本語検索時の文字化けを防止する
    // ------------------------------------------------------------
    String encodedSearchKeyword = URLEncoder.encode(searchKeyword, "UTF-8");
    String pagingBaseParam = "searchKeyword=" + encodedSearchKeyword + "&pageSize=" + pageSize;

    User loginUser = (User) session.getAttribute("loginUser");
%>
<!DOCTYPE html>
<html lang="ja">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no">

<link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
<link rel="stylesheet"
      href="https://maxcdn.bootstrapcdn.com/bootstrap/4.0.0-beta/css/bootstrap.min.css"
      integrity="sha384-/Y6pD6FV/Vv2HJnA6t+vslU6fwYXjCFtcEpHbNJ0lyAFsXTsjBbfaDjzALeQsN6M"
      crossorigin="anonymous">
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/app-common.css?v=20260630_error_highlight">

<title>UserMaster</title>
</head>
<body>

<!-- ------------------------------------------------------------
     ヘッダー：dailyAssemblyWorkのlist系画面と同じ固定ナビゲーション
------------------------------------------------------------- -->
<header>
    <ul>
        <li><a href="<%= request.getContextPath() %>/UserForm">User</a></li>
        <% if (loginUser != null) { %>
            <li class="contact"><c:out value="${loginUser.name}"/>:ログイン中</li>
        <% } else { %>
            <li class="contact">localuser:ログイン中</li>
        <% } %>
    </ul>
</header>

<div class="container-fluid list-page-container">

    <% if (err != null) { %>
        <div class="alert alert-danger d-flex align-items-start" role="alert">
            <i class="bi bi-info-circle-fill custom-alert-icon"></i>
            <div class="custom-alert-text"><%= escapeHtml(err) %></div>
        </div>
    <% } %>

    <% if (msg != null) { %>
        <div class="alert alert-success d-flex align-items-start" role="alert">
            <i class="bi bi-info-circle-fill custom-alert-icon"></i>
            <div class="custom-alert-text"><%= escapeHtml(msg) %></div>
        </div>
    <% } %>

    <h4 class="list-page-title">ユーザーマスタ一覧</h4>

    <!-- ------------------------------------------------------------
         検索エリア
         userid、department、name、pin、authority、conditionをLIKE検索する
    ------------------------------------------------------------- -->
    <div class="search-area">
        <form action="<%= request.getContextPath() %>/UserList" method="post">
            <input type="hidden" name="action" value="searchKeyword">
            <%-- 検索時は現在選択中の表示件数をselectから送信し、検索結果の1ページ目を表示する --%>
            <input type="hidden" name="page" value="1">
            <input type="text"
                   id="searchInput"
                   name="searchKeyword"
                   class="form-control search-input"
                   value="<%= escapeHtml(searchKeyword) %>"
                   placeholder="ユーザーID・部署・名前・PIN・権限・状態で検索">
            <label class="page-size-label" for="pageSize">表示件数</label>
            <select id="pageSize"
                    name="pageSize"
                    class="form-control page-size-select"
                    onchange="this.form.submit();">
                <option value="25" <%= pageSize == 25 ? "selected" : "" %>>25件</option>
                <option value="50" <%= pageSize == 50 ? "selected" : "" %>>50件</option>
                <option value="100" <%= pageSize == 100 ? "selected" : "" %>>100件</option>
            </select>
            <span class="pagination-status">
                表示件数 <%= pageSize %>件 / <%= currentPage %> / <%= totalPages %>ページ（全<%= totalCount %>件）
            </span>
            <button type="submit" class="btn btn-primary search-btn">
                <i class="bi bi-search"></i>
                検索
            </button>
        </form>
    </div>

    <!-- ------------------------------------------------------------
         一覧操作フォーム
         selectedIdsをUserList ServletへPOSTし、選択削除・選択CSVで使用する
    ------------------------------------------------------------- -->
    <form action="<%= request.getContextPath() %>/UserList" method="post">
        <%-- 削除・選択CSV後も検索条件、ページ番号、表示件数を維持する --%>
        <input type="hidden" name="searchKeyword" value="<%= escapeHtml(searchKeyword) %>">
        <input type="hidden" name="page" value="<%= currentPage %>">
        <input type="hidden" name="pageSize" value="<%= pageSize %>">

        <div class="list-button-area">
            <button type="button"
                    class="btn btn-info list-action-btn"
                    onclick="location.href='<%= request.getContextPath() %>/UserForm'">
                <i class="bi bi-plus-circle"></i>
                新規作成
            </button>

            <button type="button"
                    class="btn btn-secondary list-action-btn"
                    onclick="location.href='<%= request.getContextPath() %>/UserList?<%= pagingBaseParam %>&page=<%= currentPage %>'">
                <i class="bi bi-arrow-clockwise"></i>
                一覧更新
            </button>

            <button type="submit"
                    name="action"
                    value="downloadSelected"
                    class="btn btn-success list-action-btn"
                    onclick="return confirmAndDisableSelected();">
                <i class="bi bi-filetype-csv"></i>
                選択項目 CSV
            </button>

            <button type="submit"
                    name="action"
                    value="deleteSelected"
                    class="btn btn-danger list-action-btn"
                    onclick="return confirmSelectedDelete();">
                <i class="bi bi-trash"></i>
                選択項目 削除
            </button>
        </div>

        <% if (!userlist.isEmpty()) { %>
            <div class="list-table-wrap">
                <table class="table table-bordered list-table">
                    <thead>
                        <tr>
                            <th class="check-cell">
                                <input type="checkbox" id="selectAll" onclick="toggleSelectAll(this)">
                            </th>
                            <th style="width: 130px;">ユーザーID</th>
                            <th style="width: 220px;">部署</th>
                            <th style="width: 180px;">名前</th>
                            <th style="width: 90px;">PIN</th>
                            <th style="width: 120px;">権限</th>
                            <th style="width: 100px;">状態</th>
                            <th class="operation-cell">操作項目</th>
                        </tr>
                    </thead>
                    <tbody>
                        <% for (UserInfo u : userlist) { %>
                            <tr>
                                <td class="select-cell">
                                    <input type="checkbox" name="selectedIds" value="<%= u.getId() %>">
                                </td>
                                <td><%= escapeHtml(u.getUserid()) %></td>
                                <td><%= escapeHtml(u.getDepartment()) %></td>
                                <td><%= escapeHtml(u.getName()) %></td>
                                <td><%= escapeHtml(u.getPin()) %></td>
                                <td><%= escapeHtml(u.getAuthority()) %></td>
                                <td><%= escapeHtml(u.getCondition()) %></td>
                                <td class="operation-cell">
                                    <a href="<%= request.getContextPath() %>/UserForm?action=update&id=<%= u.getId() %>"
                                       class="btn btn-primary btn-sm">
                                        <i class="bi bi-pencil-square"></i>
                                        更新
                                    </a>

                                    <a href="<%= request.getContextPath() %>/UserList?action=delete&id=<%= u.getId() %>&<%= pagingBaseParam %>&page=<%= currentPage %>"
                                       class="btn btn-danger btn-sm"
                                       onclick="return confirm('削除してよろしいですか？');">
                                        <i class="bi bi-trash"></i>
                                        削除
                                    </a>

                                    <a href="<%= request.getContextPath() %>/UserList?action=download&id=<%= u.getId() %>&<%= pagingBaseParam %>&page=<%= currentPage %>"
                                       id="downloadBtn_<%= u.getId() %>"
                                       class="btn btn-success btn-sm"
                                       onclick="return confirmDownload('CSVを出力してよろしいですか？', '<%= u.getId() %>');">
                                        <i class="bi bi-filetype-csv"></i>
                                        CSV
                                    </a>
                                </td>
                            </tr>
                        <% } %>
                    </tbody>
                </table>
            </div>
        <% } else { %>
            <div class="no-data-message">
                表示するユーザーがありません。
            </div>
        <% } %>

        <!-- ------------------------------------------------------------
             ページ移動エリア
             dailyMoldingWorkと同じく一覧下部に◀▶と現在ページ情報を表示する
        ------------------------------------------------------------- -->
        <div class="pagination-area">
            <% if (currentPage > 1) { %>
                <a class="btn btn-secondary pagination-btn"
                   href="<%= request.getContextPath() %>/UserList?<%= pagingBaseParam %>&page=<%= currentPage - 1 %>">◀</a>
            <% } else { %>
                <button type="button" class="btn btn-secondary pagination-btn" disabled>◀</button>
            <% } %>

            <span class="pagination-status">
                表示件数 <%= pageSize %>件 / <%= currentPage %> / <%= totalPages %>ページ（全<%= totalCount %>件）
            </span>

            <% if (currentPage < totalPages) { %>
                <a class="btn btn-secondary pagination-btn"
                   href="<%= request.getContextPath() %>/UserList?<%= pagingBaseParam %>&page=<%= currentPage + 1 %>">▶</a>
            <% } else { %>
                <button type="button" class="btn btn-secondary pagination-btn" disabled>▶</button>
            <% } %>
        </div>
    </form>
</div>

<footer>
    <ul>
        <%-- userMaster単体には/mainが存在しないため、戻る先は実在するログイン画面に統一する --%>
        <li><a href="<%= request.getContextPath() %>/Logout">Logout</a></li>
    </ul>
</footer>

<script>
// ------------------------------------------------------------
// 処理概要：入力欄フォーカス時にメッセージを非表示にする
// 目的　　：検索や操作を続ける際に古いメッセージで確認漏れが起きないようにする
// ------------------------------------------------------------
const kanaMap = {
    "ガ":"ｶﾞ","ギ":"ｷﾞ","グ":"ｸﾞ","ゲ":"ｹﾞ","ゴ":"ｺﾞ","ザ":"ｻﾞ","ジ":"ｼﾞ","ズ":"ｽﾞ","ゼ":"ｾﾞ","ゾ":"ｿﾞ",
    "ダ":"ﾀﾞ","ヂ":"ﾁﾞ","ヅ":"ﾂﾞ","デ":"ﾃﾞ","ド":"ﾄﾞ","バ":"ﾊﾞ","ビ":"ﾋﾞ","ブ":"ﾌﾞ","ベ":"ﾍﾞ","ボ":"ﾎﾞ",
    "パ":"ﾊﾟ","ピ":"ﾋﾟ","プ":"ﾌﾟ","ペ":"ﾍﾟ","ポ":"ﾎﾟ","ヴ":"ｳﾞ","。":"｡","「":"｢","」":"｣","、":"､","・":"･",
    "ヲ":"ｦ","ァ":"ｧ","ィ":"ｨ","ゥ":"ｩ","ェ":"ｪ","ォ":"ｫ","ャ":"ｬ","ュ":"ｭ","ョ":"ｮ","ッ":"ｯ","ー":"ｰ",
    "ア":"ｱ","イ":"ｲ","ウ":"ｳ","エ":"ｴ","オ":"ｵ","カ":"ｶ","キ":"ｷ","ク":"ｸ","ケ":"ｹ","コ":"ｺ",
    "サ":"ｻ","シ":"ｼ","ス":"ｽ","セ":"ｾ","ソ":"ｿ","タ":"ﾀ","チ":"ﾁ","ツ":"ﾂ","テ":"ﾃ","ト":"ﾄ",
    "ナ":"ﾅ","ニ":"ﾆ","ヌ":"ﾇ","ネ":"ﾈ","ノ":"ﾉ","ハ":"ﾊ","ヒ":"ﾋ","フ":"ﾌ","ヘ":"ﾍ","ホ":"ﾎ",
    "マ":"ﾏ","ミ":"ﾐ","ム":"ﾑ","メ":"ﾒ","モ":"ﾓ","ヤ":"ﾔ","ユ":"ﾕ","ヨ":"ﾖ","ラ":"ﾗ","リ":"ﾘ",
    "ル":"ﾙ","レ":"ﾚ","ロ":"ﾛ","ワ":"ﾜ","ン":"ﾝ"
};

function toHalfWidthKatakana(value) {
    return (value || "").replace(/[ガギグゲゴザジズゼゾダヂヅデドバビブベボパピプペポヴ。「」、・ヲァィゥェォャュョッーアイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワン]/g, function(ch) {
        return kanaMap[ch] || ch;
    });
}

function convertPageKatakanaToHalfWidth() {
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    const textNodes = [];
    let node;
    while ((node = walker.nextNode())) {
        textNodes.push(node);
    }
    textNodes.forEach(function(textNode) {
        textNode.nodeValue = toHalfWidthKatakana(textNode.nodeValue);
    });

    document.querySelectorAll("input, textarea, option").forEach(function(element) {
        if (element.placeholder) {
            element.placeholder = toHalfWidthKatakana(element.placeholder);
        }
        if (element.value) {
            element.value = toHalfWidthKatakana(element.value);
        }
        if (element.textContent) {
            element.textContent = toHalfWidthKatakana(element.textContent);
        }
    });
}

const forms = document.getElementsByClassName("form-control");
const alerts = document.getElementsByClassName("alert");

for (let i = 0; i < forms.length; i++) {
    forms[i].addEventListener("focus", () => {
        for (let j = 0; j < alerts.length; j++) {
            alerts[j].style.display = "none";
        }
    });
}

// 一覧ヘッダーのチェックボックスで、全明細の選択状態を切り替える
function toggleSelectAll(source) {
    const checkboxes = document.getElementsByName("selectedIds");

    for (let i = 0; i < checkboxes.length; i++) {
        checkboxes[i].checked = source.checked;
    }
}

// 選択削除前に、1件以上選択されていることと削除意思を確認する
function confirmSelectedDelete() {
    const checkedItems = document.querySelectorAll("input[name='selectedIds']:checked");

    if (checkedItems.length === 0) {
        alert("削除する項目を選択してください。");
        return false;
    }

    return confirm("選択した項目を削除してよろしいですか？");
}

// 行単位CSV出力時に確認する
function confirmDownload(message, id) {
    return confirm(message);
}

// 選択CSV出力前に、1件以上選択されていることを確認する
function confirmAndDisableSelected() {
    const checkedItems = document.querySelectorAll("input[name='selectedIds']:checked");

    if (checkedItems.length === 0) {
        alert("CSV出力する項目を選択してください。");
        return false;
    }

    if (!confirm("選択した項目をCSV出力してよろしいですか？")) {
        return false;
    }

    return true;
}

// 初期表示時に画面上のカタカナ表記を半角へ統一する
document.addEventListener("DOMContentLoaded", function() {
    convertPageKatakanaToHalfWidth();
});
</script>
</body>
</html>
