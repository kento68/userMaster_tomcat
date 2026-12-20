<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="model.*"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ page import="util.FormValueNormalizer" %>

<%!
    /**
     * 入力値をHTML属性へ出力するためのエスケープ処理。
     *
     * 処理内容：
     * ・nullの場合は空文字として扱う
     * ・カタカナは半角へ変換する
     * ・HTML属性内で問題となる記号をエスケープする
     *
     * 目的：
     * ・画面表示崩れを防止する
     * ・HTMLタグ混入による表示不具合を防止する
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
    // 処理概要：ユーザー入力画面の初期値をServletから受け取る
    // 目的　　：新規登録・更新・入力エラー戻りで同じJSPを使用する
    // 補足　　：入力エラー時はServlet側で入力値を保持して再表示する
    // ------------------------------------------------------------
    UserInfo userinfo = (UserInfo) request.getAttribute("userinfo");

    String id = userinfo == null || userinfo.getId() <= 0 ? "" : String.valueOf(userinfo.getId());
    String userid = userinfo == null ? "" : userinfo.getUserid();
    String department = userinfo == null ? "" : userinfo.getDepartment();
    String name = userinfo == null ? "" : userinfo.getName();
    String pin = userinfo == null ? "" : userinfo.getPin();
    String authority = userinfo == null ? "" : userinfo.getAuthority();
    String condition = userinfo == null ? "" : userinfo.getCondition();

    String err = (String) request.getAttribute("err");
    String msg = (String) request.getAttribute("msg");

    // セッションスコープからログインユーザー情報を取得する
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
<link rel="stylesheet" type="text/css"
      href="${pageContext.request.contextPath}/css/app-common.css?v=20260630_error_highlight">

<title>UserMaster</title>
</head>

<body class="<%= err != null ? "has-input-error" : "" %>">

<!-- ------------------------------------------------------------
     ヘッダー
     管理者ログイン時のみUserListへのリンクを表示する
------------------------------------------------------------- -->
<header>
    <ul>
        <% if (loginUser != null && loginUser.isAdmin()) { %>
            <li><a href="<%= request.getContextPath() %>/UserList">User</a></li>
        <% } %>

        <% if (loginUser != null) { %>
            <li class="contact"><c:out value="${loginUser.name}"/>:ログイン中</li>
        <% } else { %>
            <li class="contact">localuser:ログイン中</li>
        <% } %>
    </ul>
</header>

<div class="container-fluid list-page-container">

    <!-- ------------------------------------------------------------
         エラーメッセージ表示
         Servlet側で入力チェックNGになった場合に表示する
    ------------------------------------------------------------- -->
    <% if (err != null) { %>
        <div class="alert alert-danger d-flex align-items-start" role="alert">
            <i class="bi bi-info-circle-fill custom-alert-icon"></i>
            <div class="custom-alert-text"><%= escapeHtml(err) %></div>
        </div>
    <% } %>

    <!-- ------------------------------------------------------------
         完了メッセージ表示
         登録・更新が正常終了した場合に表示する
    ------------------------------------------------------------- -->
    <% if (msg != null) { %>
        <div class="alert alert-success d-flex align-items-start" role="alert">
            <i class="bi bi-info-circle-fill custom-alert-icon"></i>
            <div class="custom-alert-text"><%= escapeHtml(msg) %></div>
        </div>
    <% } %>

    <%-- 画面側の必須チェック結果を、登録完了メッセージと同じ上部メッセージ位置へ表示する --%>
    <div id="client-validation-message-area"></div>

    <h4 class="list-page-title">
        ユーザーマスタ <%= id.isEmpty() ? "新規作成" : "更新" %>
    </h4>

    <%--
        HTML5標準バリデーションを止める。
        必須チェック・形式チェックはUserForm Servlet側へ統一する。
        これにより、未入力エラー時も入力値を保持したまま共通エラー表示できる。
    --%>
    <form id="Form" action="<%= request.getContextPath() %>/UserForm" method="post" novalidate>

        <!-- ------------------------------------------------------------
             基本情報入力
             UserForm ServletでDB登録前に同じ正規化・入力チェックを再実行する
        ------------------------------------------------------------- -->
        <fieldset class="form-frame">
            <legend>基本情報</legend>

            <div class="frame-note">
                ﾕｰｻﾞIDはSQL側で自動採番されるため、新規作成時は未入力で問題ありません。<br>
                部署、名前、PIN、権限、状態を入力してください。
            </div>

            <div class="form-row">
                <div class="form-group col-sm-6">
                    <label for="userid" id="userid_label"><b>ﾕｰｻﾞID:</b></label>

                    <%--
                        ﾕｰｻﾞIDはSQL側で自動採番する。
                        新規作成時は未入力OK。
                        更新時は既存のﾕｰｻﾞIDを表示する。
                        手入力による変更を防止するため、画面上はdisabledにしている。
                        maxlengthを使うとalertが発火しないため、文字数制限はJavaScript側で行う。
                    --%>
                    <input type="text" class="form-control" id="userid" name="userid"
                           value="<%= escapeHtml(userid) %>" pattern="[A-Za-z0-9]*" placeholder="自動採番されます" disabled>
                </div>

                <div class="form-group col-sm-6">
                    <label for="department" class="required-label"><b>部署:</b></label>

                    <%--
                        部署は必須項目。
                        requiredは画面上の目印として残すが、実際の必須チェックはServlet側で行う。
                    --%>
                    <select class="form-control" id="department" name="department" required>
                        <option value="">部署を選択してください</option>
                        <option value="滋賀事業所 検査・物流">滋賀事業所 検査・物流</option>
                        <option value="滋賀事業所 営業G">滋賀事業所 営業G</option>
                        <option value="滋賀事業所 品質管理">滋賀事業所 品質管理</option>
                        <option value="滋賀工場 樹脂製造G">滋賀工場 樹脂製造G</option>
                        <option value="滋賀工場 ゴム製造G">滋賀工場 ゴム製造G</option>
                        <option value="本社 技術センター">本社 技術センター</option>
                        <option value="管理者">管理者</option>
                    </select>
                </div>
            </div>

            <div class="form-row">
                <div class="form-group col-sm-6">
                    <label for="name" class="required-label"><b>名前:</b></label>

                    <%--
                        名前は必須項目。
                        日本語、半角英字、半角スペースを許可する。
                        入力後、JavaScript側で前後スペース除去と半角変換を行う。
                    --%>
                    <input type="text" class="form-control" id="name" name="name"
                           value="<%= escapeHtml(name) %>" pattern="[一-龯ぁ-んァ-ヶーｦ-ﾟA-Za-z ]+" placeholder="日本語、半角英字、半角スペース" required>
                </div>

                <div class="form-group col-sm-6">
                    <label for="pin" class="required-label"><b>PIN:</b></label>

                    <%--
                        PINは必須項目。
                        ログイン等で使用するため、半角数字4桁以内に制限する。
                        maxlengthを使うと5文字目が入力されずalertが発火しないため、JavaScript側で制御する。
                    --%>
                    <input type="text" class="form-control" id="pin" name="pin"
                           value="<%= escapeHtml(pin) %>" pattern="[0-9]{1,4}" inputmode="numeric" placeholder="半角数字4桁以内" required>
                </div>
            </div>

            <div class="form-row">
                <div class="form-group col-sm-6">
                    <label for="authority" class="required-label"><b>権限:</b></label>

                    <%--
                        権限は必須項目。
                        管理者・承認者・作業者から選択する。
                    --%>
                    <select class="form-control" id="authority" name="authority" required>
                        <option value="">権限を選択してください</option>
                        <option value="管理者">管理者</option>
                        <option value="承認者">承認者</option>
                        <option value="作業者">作業者</option>
                    </select>
                </div>

                <div class="form-group col-sm-6">
                    <label for="condition" class="required-label"><b>状態:</b></label>

                    <%--
                        状態は必須項目。
                        使用可能なユーザーは有効、使用停止する場合は無効を選択する。
                    --%>
                    <select class="form-control" id="condition" name="condition" required>
                        <option value="">状態を選択してください</option>
                        <option value="有効">有効</option>
                        <option value="無効">無効</option>
                    </select>
                </div>
            </div>
        </fieldset>

        <!-- ------------------------------------------------------------
             登録・更新ボタン
             type="submit"ではなくtype="button"にする。
             これにより、onclick内のsubmitForm()で確実に送信処理を制御できる。
        ------------------------------------------------------------- -->
        <div class="button-area">
            <button type="button" class="btn btn-primary custom-btn" id="registration" onclick="submitForm()">
                <%= id.isEmpty() ? "登録" : "更新" %>
            </button>
        </div>

        <%--
            更新時のみDB上のidをhiddenで送信する。
            新規作成時はid未設定のため送信しない。
        --%>
        <% if (!id.isEmpty()) { %>
            <input type="hidden" name="id"
                   value="<%= id %>">
        <% } %>
    </form>
</div>

<footer>
    <ul>
        <li><a href="<%= request.getContextPath() %>/UserList">戻る</a></li>
    </ul>
</footer>

<script>
// ------------------------------------------------------------
// 処理概要：ユーザー入力値を送信前に正規化する
// 目的　　：表記ゆれ、登録エラー、画面表示不具合を防止する
// 処理内容：前後スペース除去、半角変換、不正文字除去を行う
// ------------------------------------------------------------

/**
 * 全角カタカナを半角カタカナへ変換するための対応表。
 *
 * 目的：
 * ・画面表示とDB登録値の表記ゆれを抑える
 * ・カタカナ表記を半角へ統一する
 */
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

/**
 * 指定された文字列内の全角カタカナを半角カタカナへ変換する。
 */
function toHalfWidthKatakana(value) {
    return (value || "").replace(/[ガギグゲゴザジズゼゾダヂヅデドバビブベボパピプペポヴ。「」、・ヲァィゥェォャュョッーアイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワン]/g, function(ch) {
        return kanaMap[ch] || ch;
    });
}

/**
 * 画面上に表示されるカタカナを半角へ変換する。
 *
 * 処理対象：
 * ・通常テキスト
 * ・input / textarea / option / button の表示文字
 *
 * 注意：
 * ・画面表示の統一が目的
 * ・DB登録前の入力値正規化はnormalizeFormInputsで別途行う
 */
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

    document.querySelectorAll("input, textarea, option, button").forEach(function(element) {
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

/**
 * 通常入力値の正規化を行う。
 *
 * 処理内容：
 * ・全角カタカナを半角カタカナへ変換
 * ・全角英数字記号を半角へ変換
 * ・全角スペースを半角スペースへ変換
 * ・HTML表示に影響する < > を除去
 * ・前後スペースを除去
 */
function normalizeFormValue(value) {
    if (!value) {
        return "";
    }

    return toHalfWidthKatakana(value)
        .replace(/[\uFF01-\uFF5E]/g, function(s) {
            return String.fromCharCode(s.charCodeAt(0) - 0xFEE0);
        })
        .replace(/\u3000/g, " ")
        .replace(/[<>]/g, "")
        .trim();
}

/**
 * 名前項目専用の正規化を行う。
 *
 * 名前は日本語を許可する。
 * ただし、文字間の空白は半角スペース1つに統一する。
 */
function normalizeNameValue(value) {
    return normalizeFormValue(value).replace(/\s+/g, " ");
}

/**
 * form内の入力値を送信前に一括で正規化する。
 *
 * 対象：
 * ・input type="text"
 * ・textarea
 */
function normalizeFormInputs(form) {
    const elements = form.querySelectorAll("input[type='text'], textarea");

    elements.forEach(function(element) {
        if (element.id === "name") {
            element.value = normalizeNameValue(element.value);
        } else {
            element.value = normalizeFormValue(element.value);
        }
    });
}

/**
 * 初期表示時の処理。
 *
 * 処理内容：
 * ・画面表示文字の半角カタカナ統一
 * ・Servletから受け取ったselect初期値を反映
 * ・入力欄からフォーカスが外れた時点で入力値を正規化
 * ・文字数上限制御を設定
 */
document.addEventListener("DOMContentLoaded", function() {
    convertPageKatakanaToHalfWidth();

    setValue("department", "<%= escapeHtml(department) %>");
    setValue("authority", "<%= escapeHtml(authority) %>");
    setValue("condition", "<%= escapeHtml(condition) %>");

    const form = document.getElementById("Form");
    const elements = form.querySelectorAll("input[type='text'], textarea");

    elements.forEach(function(element) {
        element.addEventListener("blur", function() {
            if (this.id === "name") {
                this.value = normalizeNameValue(this.value);
            } else {
                this.value = normalizeFormValue(this.value);
            }
        });
    });

    // ﾕｰｻﾞIDはSQL側で自動採番されるため未入力OK。
    // disabled状態では入力できないが、将来的に手入力へ変更した場合に備えて制限を設定する。
    setMaxLengthLimit("userid", 10, "ﾕｰｻﾞID");

    // PINはログイン等で使用するため、4文字までに制限する。
    // maxlength属性は使わず、JavaScript側でalertを出して制御する。
    setMaxLengthLimit("pin", 4, "ﾊﾟｽﾜｰﾄﾞ(PIN)");
});

/**
 * 登録・更新ボタン押下時の処理。
 *
 * 処理内容：
 * ・送信前に入力値を正規化する
 * ・disabled状態のﾕｰｻﾞIDを送信対象に戻す
 * ・Servlet側の入力チェックへ送信する
 *
 * 補足：
 * ・登録ボタンはtype="button"のため、event.preventDefault()は不要
 * ・必須チェックはServlet側で統一する
 */
function submitForm() {
    const form = document.getElementById("Form");

    // ------------------------------------------------------------
    // 処理概要：送信前に入力値を画面側で正規化し、未入力チェックを行う
    // 目的　　：Servletへ送る前に表記ゆれと入力漏れを減らし、現場での再入力を分かりやすくする
    // 注意点　：最終的な正規化・形式チェックはUserForm Servlet側でも必ず実行する
    // ------------------------------------------------------------
    // 送信前に入力値を正規化する
    normalizeFormInputs(form);
    document.body.classList.add("has-input-error");
    clearInputErrors();

    // 新規作成・更新のどちらでも、未入力必須項目は赤字・赤枠で表示して送信を止める
    if (!validateRequiredFieldsBeforeSubmit(form)) {
        return;
    }

    /*
     * ﾕｰｻﾞIDはSQL側で自動採番されるため、新規作成時は未入力で問題ない。
     * ただし、更新時に既存のﾕｰｻﾞIDをServlet側で参照する可能性があるため、
     * disabledを解除して送信対象に含める。
     */
    const useridElement = document.getElementById("userid");

    if (useridElement) {
        useridElement.removeAttribute("disabled");
    }

    /*
     * HTML5標準バリデーションはnovalidateで停止している。
     * 必須チェック・形式チェックはUserForm Servlet側で行う。
     */
    form.submit();
}

/**
 * 必須項目の未入力を画面側で確認する。
 * Servlet側チェックの前に赤枠表示を行い、作業者が修正箇所をすぐ把握できるようにする。
 */
function validateRequiredFieldsBeforeSubmit(form) {
    const requiredFields = form.querySelectorAll(".form-control[required]");
    let firstInvalidField = null;

    // 必須項目を全件確認し、未入力欄はすべて赤枠・赤字にする
    // フォーカス移動は最初の未入力項目だけに行い、作業者が先頭から修正できるようにする
    requiredFields.forEach(function(field) {
        if (!field.checkValidity()) {
            markInputError(field);
        }

        if (!field.checkValidity() && firstInvalidField === null) {
            firstInvalidField = field;
        }
    });

    if (firstInvalidField !== null) {
        // focus時に既存alertを閉じる処理があるため、先にフォーカスしてから上部メッセージを表示する
        firstInvalidField.focus();
        showClientValidationError("未記入の項目があります。必須項目を確認してください。");
        return false;
    }

    return true;
}

/**
 * 入力エラー表示を解除する。
 * 新規作成・更新の再チェック時に、前回の赤枠・赤字と上部メッセージが残らないようにする。
 */
function clearInputErrors() {
    document.querySelectorAll(".input-error").forEach(function(element) {
        element.classList.remove("input-error");
    });

    document.querySelectorAll(".input-error-label").forEach(function(element) {
        element.classList.remove("input-error-label");
    });

    const errorElement = document.getElementById("client-validation-error");
    if (errorElement) {
        errorElement.remove();
    }
}

/**
 * 未入力の入力欄と対応ラベルを赤枠・赤字にする。
 * 項目ごとのメッセージは出さず、説明文は画面上部メッセージ欄へ集約する。
 */
function markInputError(field) {
    field.classList.add("input-error");

    // 入力欄と同じform-group内のlabelを赤字にする
    // labelのidに依存しないため、select/inputどちらでも同じ処理を使える
    const formGroup = field.closest(".form-group");
    const label = formGroup ? formGroup.querySelector("label") : null;

    if (label) {
        label.classList.add("input-error-label");
    }

    const clearFieldError = function() {
        field.classList.remove("input-error");

        if (label) {
            label.classList.remove("input-error-label");
        }
    };

    field.addEventListener("input", clearFieldError, { once: true });
    field.addEventListener("change", clearFieldError, { once: true });
}

/**
 * 画面側の必須チェックメッセージを、登録完了メッセージと同じ上部位置へ表示する。
 */
function showClientValidationError(message) {
    let errorElement = document.getElementById("client-validation-error");

    if (!errorElement) {
        // メッセージ要素は必要になった時だけ生成する
        // 登録完了メッセージと同じ上部領域へ追加し、項目ごとの重複表示を避ける
        errorElement = document.createElement("div");
        errorElement.id = "client-validation-error";
        errorElement.className = "alert alert-danger d-flex align-items-start";
        errorElement.setAttribute("role", "alert");

        const messageArea = document.getElementById("client-validation-message-area");
        if (messageArea) {
            messageArea.appendChild(errorElement);
        }
    }

    errorElement.innerHTML = '<i class="bi bi-info-circle-fill custom-alert-icon"></i>'
            + '<div class="custom-alert-text"></div>';
    errorElement.querySelector(".custom-alert-text").textContent = message;
    errorElement.style.display = "flex";
    errorElement.scrollIntoView({ behavior: "smooth", block: "start" });
}

/**
 * select項目へ初期値を反映する。
 *
 * 対象：
 * ・部署
 * ・権限
 * ・状態
 */
function setValue(name, value) {
    const element = document.getElementsByName(name)[0];

    if (element) {
        element.value = value ? value : "";
    }
}

/**
 * 入力項目へフォーカスした際に、表示中のアラートを非表示にする。
 *
 * 目的：
 * ・入力修正時に過去のエラー表示を残さない
 * ・再入力作業を見やすくする
 */
const forms = document.getElementsByClassName("form-control");
const alerts = document.getElementsByClassName("alert");

for (let i = 0; i < forms.length; i++) {
    forms[i].addEventListener("focus", function() {
        for (let j = 0; j < alerts.length; j++) {
            // 画面側必須チェックメッセージは、focus直後も表示を維持する
            // これを隠すと、未入力欄へフォーカスした瞬間に上部メッセージが消えてしまう
            if (alerts[j].id === "client-validation-error") {
                continue;
            }
            alerts[j].style.display = "none";
        }
    });
}

/**
 * 入力文字数の上限を制御する共通関数。
 *
 * 処理内容：
 * ・指定した入力項目の文字数を監視する
 * ・最大文字数を超えた場合は、超過分を切り捨てる
 * ・作業者へ分かるようにalertで通知する
 *
 * 注意：
 * ・maxlength属性を使うと、ブラウザ側で先に入力が止まる
 * ・その場合、this.value.length > maxLength が成立せずalertが出ない
 * ・そのため、maxlength属性は使わず、この関数で文字数制御を行う
 */
function setMaxLengthLimit(elementId, maxLength, itemName) {
    const element = document.getElementById(elementId);

    // 対象項目が存在しない画面でもエラーにならないようにする
    if (!element) {
        return;
    }

    element.addEventListener("input", function () {
        if (this.value.length > maxLength) {
            this.value = this.value.slice(0, maxLength);
            alert(itemName + "は最大" + maxLength + "文字まで入力できます。");
        }
    });
}
</script>
</body>
</html>
