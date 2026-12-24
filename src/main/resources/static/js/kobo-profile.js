/*
  Kobo Profile — 프로필 수정 화면의 실시간 미리보기 (templates/mypage/profile_edit.html 전용)

  1) 닉네임·소개글을 입력하면 위쪽 미리보기가 바로 바뀜
  2) 헤더 색 견본을 누르면 미리보기 헤더 색이 바뀜
  3) 사진을 고르면 미리보기에 바로 보여주고, 2MB 가 넘으면 저장 전에 알려줌
     (서버도 한 번 더 확인. 여기는 기다리지 않고 알려주기 위한 것)
  4) 소개글 글자 수 세기 (150자)

 kobo-i18n.js 는 문구를 data-i18n 으로 바꾸기만 하고, 이 파일은 문구를 직접 만들지 않음
 */

(function () {
    'use strict';

    var MAX_BYTES = 2 * 1024 * 1024;   // ProfileService.MAX_IMAGE_BYTES 와 같은 값이어야 함

    function init() {
        var form = document.getElementById('profileForm');
        if (!form) { return; }

        var nick = document.getElementById('nickname');
        var bio = document.getElementById('bio');
        var file = document.getElementById('profileImageFile');
        var remove = form.querySelector('input[name="removeImage"][type="checkbox"]');
        var previewName = document.getElementById('pfPreviewName');
        var previewBio = document.getElementById('pfPreviewBio');
        var previewCover = document.getElementById('pfPreviewCover');
        var avatar = form.querySelector('.pf--preview .avatar');
        var photoError = document.getElementById('photoError');
        var count = document.getElementById('bioCount');
        var COLORS = ['strawberry', 'butter', 'mint', 'lilac'];
        var objectUrl = null;

        // 1) 닉네임 → 미리보기 이름 + 아바타 첫 글자
        function syncName() {
            var v = nick.value.trim();
            previewName.textContent = v;
            var letter = avatar && avatar.querySelector('.avatar__letter');
            if (letter) { letter.textContent = v ? v.charAt(0) : '?'; }
        }

        //4) 소개글 → 미리보기 + 글자 수 (줄바꿈은 서버와 같이 \n 하나로 셈)
        function syncBio() {
            previewBio.textContent = bio.value;
            count.textContent = String(bio.value.replace(/\r\n/g, '\n').length);
        }

        // 3) 사진 미리보기. 아바타 안의 <img> 를 바꿔 끼움 (없으면 새로 만듦)
        function currentImg() {
            return avatar ? avatar.querySelector('.avatar__img') : null;
        }
        function showImage(src) {
            var img = currentImg();
            if (!img && avatar) {
                img = document.createElement('img');
                img.className = 'avatar__img';
                img.alt = '';
                avatar.appendChild(img);
            }
            if (img) { img.classList.remove('is-broken'); img.hidden = !src; if (src) { img.src = src; } }
        }

        nick.addEventListener('input', syncName);
        bio.addEventListener('input', syncBio);

        // 2) 헤더 색
        form.addEventListener('change', function (e) {
            var t = e.target;
            if (t && t.name === 'coverColor') {
                COLORS.forEach(function (c) { previewCover.classList.remove('pf__cover--' + c); });
                previewCover.classList.add('pf__cover--' + t.value);
            }
        });

        file.addEventListener('change', function () {
            photoError.hidden = true;
            var f = file.files && file.files[0];
            if (!f) { return; }
            if (f.size > MAX_BYTES) {
                file.value = '';              // 너무 큰 파일은 선택을 취소해서 그대로 전송되지 않게
                photoError.hidden = false;
                return;
            }
            if (objectUrl) { URL.revokeObjectURL(objectUrl); }
            objectUrl = URL.createObjectURL(f);
            showImage(objectUrl);
            if (remove) { remove.checked = false; }   // 새 사진을 고르면 '삭제' 체크는 의미가 없음
        });

        // '현재 사진 삭제' 체크 → 미리보기에서 사진을 숨기고 글자 아바타로
        if (remove) {
            remove.addEventListener('change', function () {
                var img = currentImg();
                if (remove.checked) {
                    file.value = '';
                    if (img) { img.hidden = true; }
                } else if (img && img.getAttribute('src')) {
                    img.hidden = false;
                }
            });
        }

        syncName();
        syncBio();
    }

    document.addEventListener('DOMContentLoaded', init);
})();
