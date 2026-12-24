/*
 Kobo UI — 모든 페이지에서 공통으로 쓰는 작은 동작들

 여러 페이지에서 같이 쓰는 동작을 한곳에 모음
   1) 모바일 메뉴 열고 닫기
   2) 현재 페이지 메뉴 강조 (aria-current)
   3) 확인창: data-confirm="문구키" 를 form/a 에 붙이면 클릭 전에 확인
   4) 알림 닫기: data-dismiss 버튼
   5) 이미지 로딩 실패 시 깨진 아이콘 대신 파스텔 자리표시 배경만 보여주기
   6) 헤더의 '닉네임님 ▼' 계정 메뉴 열고 닫기
   7) data-autosubmit 이 붙은 <select> 는 값을 바꾸면 폼을 바로 제출 (작품 목록 정렬)
 */

(function () {
    'use strict';

    // 1) 모바일 메뉴
    //   기존 CSS에는 모바일 메뉴 스타일만 있고 열기 버튼이 헤더에 없어서 메뉴가 동작하지 않았음
    function initMenu() {
        var btn = document.getElementById('menuBtn');
        var menu = document.getElementById('siteMenu');
        if (!btn || !menu) { return; }

        function setOpen(open) {
            btn.setAttribute('aria-expanded', open ? 'true' : 'false');
            menu.classList.toggle('is-open', open);
        }

        btn.addEventListener('click', function () {
            setOpen(btn.getAttribute('aria-expanded') !== 'true');
        });
        document.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') { setOpen(false); }
        });
        // 메뉴 안의 링크를 누르면 닫음
        menu.addEventListener('click', function (e) {
            if (e.target.closest && e.target.closest('a')) { setOpen(false); }
        });
    }

    // 2) 현재 페이지 표시
    //   상단 메뉴에서 지금 보고 있는 카테고리를 알려줌
    //          (서버에서 현재 주소를 알아내려면 Thymeleaf 3.1에서 막힌 #httpServletRequest가 필요해서 JS로 처리)
    function markCurrentNav() {
        var links = document.querySelectorAll('.site-nav a');
        var path = window.location.pathname;
        var params = new URLSearchParams(window.location.search);
        var category = params.get('category') || 'ALL';
        for (var i = 0; i < links.length; i++) {
            var url = new URL(links[i].href, window.location.origin);
            var linkCategory = url.searchParams.get('category') || 'ALL';
            var isSame = url.pathname === path && (path.indexOf('/products') !== 0 || linkCategory === category);
            if (isSame) { links[i].setAttribute('aria-current', 'page'); }
        }

        // 작품 목록의 카테고리 탭(.is-active)도 스크린리더에 현재 위치를 알림
        var activeTabs = document.querySelectorAll('.tab.is-active');
        for (var j = 0; j < activeTabs.length; j++) { activeTabs[j].setAttribute('aria-current', 'page'); }
    }

    // 3) 확인창 — <form data-confirm="ord.confirmCancel"> / <a data-confirm="...">
    document.addEventListener('submit', function (e) {
        var key = e.target.getAttribute && e.target.getAttribute('data-confirm');
        if (key && !window.confirm(window.koboT(key))) { e.preventDefault(); }
    });
    document.addEventListener('click', function (e) {
        var link = e.target.closest ? e.target.closest('a[data-confirm]') : null;
        if (link && !window.confirm(window.koboT(link.getAttribute('data-confirm')))) { e.preventDefault(); }

        // 4) 알림 닫기
        var closeBtn = e.target.closest ? e.target.closest('[data-dismiss]') : null;
        if (closeBtn) {
            var alertBox = closeBtn.closest('.alert');
            if (alertBox) { alertBox.remove(); }
        }
    });

    // 5) 이미지 로딩 실패 처리
    //   결제/구매내역의 기본 이미지(/images/default-thumb.png)가 프로젝트에 없어서 깨진 아이콘이 보였음
    //   실패한 이미지는 숨기고.thumb 의 파스텔 배경이 자리표시 역할을 함. (error 이벤트는 버블링 안 돼서 capture 사용)
    document.addEventListener('error', function (e) {
        if (e.target && e.target.tagName === 'IMG') { e.target.classList.add('is-broken'); }
    }, true);

    // 6) 계정 메뉴 ('닉네임님 ▼')
    //   누르면 열리고, 다시 누르거나 바깥을 누르거나 Esc 를 누르면 닫힘
    //   Esc 로 닫을 때는 포커스를 버튼으로 돌려줘서 키보드 사용자가 길을 잃지 않음
    //   열려 있는 동안 방향키(↑↓)로 항목을 옮길 수 있음
    function initUserMenu() {
        var btn = document.getElementById('userMenuBtn');
        var panel = document.getElementById('userMenuPanel');
        if (!btn || !panel) { return; }

        function setOpen(open, returnFocus) {
            btn.setAttribute('aria-expanded', open ? 'true' : 'false');
            panel.hidden = !open;
            if (!open && returnFocus) { btn.focus(); }
        }

        btn.addEventListener('click', function () {
            setOpen(btn.getAttribute('aria-expanded') !== 'true');
        });
        document.addEventListener('click', function (e) {
            if (!btn.contains(e.target) && !panel.contains(e.target)) { setOpen(false); }
        });
        document.addEventListener('keydown', function (e) {
            if (panel.hidden) { return; }
            if (e.key === 'Escape') { setOpen(false, true); return; }
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                var items = Array.prototype.slice.call(panel.querySelectorAll('a'));
                var idx = items.indexOf(document.activeElement);
                idx = e.key === 'ArrowDown' ? (idx + 1) % items.length : (idx - 1 + items.length) % items.length;
                items[idx].focus();
                e.preventDefault();
            }
        });
    }

    // 7) 자동 제출 — <select data-autosubmit> 를 바꾸면 소속 폼을 제출
    document.addEventListener('change', function (e) {
        var t = e.target;
        if (t && t.matches && t.matches('select[data-autosubmit]') && t.form) {
            if (t.form.requestSubmit) { t.form.requestSubmit(); } else { t.form.submit(); }
        }
    });

    // 8) 작품 상세 갤러리 — 작은 사진을 누르면 큰 사진(#galleryMain)이 바뀜
    document.addEventListener('click', function (e) {
        var btn = e.target && e.target.closest ? e.target.closest('[data-gallery-src]') : null;
        if (!btn) return;
        var main = document.getElementById('galleryMain');
        if (main) {
            main.src = btn.getAttribute('data-gallery-src');
            main.classList.remove('is-broken');
        }
        var all = document.querySelectorAll('[data-gallery-src]');
        for (var i = 0; i < all.length; i++) { all[i].classList.toggle('is-active', all[i] === btn); }
    });

    // 9) 상단 공지 띠 — × 를 누른 공지는 이 브라우저에서 다시 안 보임 (localStorage 는 막혀 있을 수 있어서 try/catch
    var NOTICE_KEY = 'kobo.noticeDismissed';
    function readDismissed() {
        try { return JSON.parse(window.localStorage.getItem(NOTICE_KEY) || '[]') || []; } catch (err) { return []; }
    }
    function initNoticeBars() {
        var bars = document.querySelectorAll('.notice-bar[data-notice-id]');
        if (!bars.length) return;
        var dismissed = readDismissed();
        for (var i = 0; i < bars.length; i++) {
            if (dismissed.indexOf(bars[i].getAttribute('data-notice-id')) !== -1) { bars[i].remove(); }
        }
        var wrap = document.querySelector('.notice-bars');
        if (wrap && !wrap.children.length) { wrap.remove(); }
    }
    document.addEventListener('click', function (e) {
        var btn = e.target && e.target.closest ? e.target.closest('[data-notice-close]') : null;
        if (!btn) return;
        var bar = btn.closest('.notice-bar');
        if (!bar) return;
        var id = bar.getAttribute('data-notice-id');
        var list = readDismissed();
        if (list.indexOf(id) === -1) { list.push(id); }
        try { window.localStorage.setItem(NOTICE_KEY, JSON.stringify(list.slice(-50))); } catch (err) { /* 저장 못 해도 이번 화면에서는 닫음 */ }
        bar.remove();
        var wrap = document.querySelector('.notice-bars');
        if (wrap && !wrap.children.length) { wrap.remove(); }
    });

    document.addEventListener('DOMContentLoaded', function () {
        initNoticeBars();
        initMenu();
        initUserMenu();
        markCurrentNav();
    });
})();
